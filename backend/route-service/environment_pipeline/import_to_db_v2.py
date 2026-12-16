"""Safe, audited replacement of Hanoi environmental observations.

Default is DRY RUN: validates CSV and reports counts without DB changes.
--apply: snapshot current table (committed separately), then transactionally replace
rows after staging and exhaustive row-by-row verification.
Requires: pandas, psycopg2-binary. Connection: PGHOST PGPORT PGDATABASE PGUSER PGPASSWORD.
"""
import argparse
import csv
import io
import math
import os
from datetime import datetime, timezone
from pathlib import Path

import pandas as pd
import psycopg2
from psycopg2 import sql

BASE = Path(__file__).resolve().parent
CSV_FILE = BASE / 'processed_v2' / 'hanoi_environment_cleaned_v2.csv'
SCHEMA, TABLE = 'road_network', 'environmental_observations'
MEASURES = [
    ('AQI', 'aqi'), ('CO (µg/m³)', 'co_ug_m3'), ('NO2 (µg/m³)', 'no2_ug_m3'),
    ('O3 (µg/m³)', 'o3_ug_m3'), ('PM10 (µg/m³)', 'pm10_ug_m3'),
    ('PM25 (µg/m³)', 'pm25_ug_m3'), ('SO2 (µg/m³)', 'so2_ug_m3'),
    ('Clouds (%)', 'clouds_pct'), ('Precipitation (mm)', 'precipitation_mm'),
    ('Pressure (hPa)', 'pressure_hpa'), ('Relative Humidity (%)', 'relative_humidity_pct'),
    ('Temperature (°C)', 'temperature_c'), ('UV Index (index)', 'uv_index'),
    ('Wind Speed (m/s)', 'wind_speed_m_s'),
]
COLUMNS = ['observation_time_utc', 'city', 'country_code', 'timezone'] + [db for _, db in MEASURES]
NULL_EXPECTED = {'aqi': 2, 'co_ug_m3': 74, 'no2_ug_m3': 74, 'o3_ug_m3': 74,
                 'pm10_ug_m3': 2, 'pm25_ug_m3': 2, 'so2_ug_m3': 74}
EXPECTED_ROWS = 30331


def load_csv(path):
    if not path.is_file():
        raise FileNotFoundError(path)
    df = pd.read_csv(path, encoding='utf-8-sig', low_memory=False)
    sources = ['UTC Time', 'City', 'Country code', 'timezone'] + [a for a, _ in MEASURES]
    absent = sorted(set(sources) - set(df.columns))
    if absent:
        raise ValueError(f'Missing CSV columns: {absent}')
    if len(df) != EXPECTED_ROWS:
        raise ValueError(f'Expected {EXPECTED_ROWS:,} rows, found {len(df):,}')
    utc = pd.to_datetime(df['UTC Time'], utc=True, errors='coerce')
    if utc.isna().any() or utc.duplicated().any() or not utc.is_monotonic_increasing:
        raise ValueError('UTC timestamps invalid, duplicated, or not sorted')
    df['UTC Time'] = utc
    for col in ['City', 'Country code', 'timezone']:
        if df[col].isna().any() or df[col].astype(str).str.strip().eq('').any():
            raise ValueError(f'Missing metadata: {col}')
    if not df['City'].eq('Hanoi').all() or not df['Country code'].eq('VN').all() or not df['timezone'].eq('Asia/Ho_Chi_Minh').all():
        raise ValueError('Unexpected city, country or timezone in CSV')
    for source, dest in MEASURES:
        numeric = pd.to_numeric(df[source], errors='coerce')
        if (df[source].notna() & numeric.isna()).any():
            raise ValueError(f'Invalid numeric values in {source}')
        if not numeric.dropna().map(math.isfinite).all():
            raise ValueError(f'Nonfinite numeric values in {source}')
        df[source] = numeric
        expected_null = NULL_EXPECTED.get(dest, 0)
        actual_null = int(numeric.isna().sum())
        if actual_null != expected_null:
            raise ValueError(f'NULL mismatch {source}: expected {expected_null}, got {actual_null}')
    if not df['AQI'].dropna().between(0, 500).all():
        raise ValueError('AQI outside 0..500')
    for source, dest in MEASURES:
        values = df[source].dropna()
        if dest in ('clouds_pct', 'relative_humidity_pct') and not values.between(0, 100).all():
            raise ValueError(f'Invalid percentage: {source}')
        if dest == 'pressure_hpa' and not values.between(800, 1100).all():
            raise ValueError('Invalid pressure')
        if dest == 'temperature_c' and not values.between(-30, 60).all():
            raise ValueError('Invalid temperature')
        if dest not in ('aqi', 'clouds_pct', 'relative_humidity_pct', 'pressure_hpa', 'temperature_c') and (values < 0).any():
            raise ValueError(f'Negative value: {source}')
    print(f'[CSV] Validated {len(df):,} rows; UTC {utc.iloc[0]} -> {utc.iloc[-1]}')
    return df


def copy_stream(df):
    output = io.StringIO(newline='')
    writer = csv.writer(output, lineterminator='\n')
    for values in df[['UTC Time', 'City', 'Country code', 'timezone'] + [s for s, _ in MEASURES]].itertuples(index=False, name=None):
        writer.writerow([values[0].isoformat()] + [v if pd.notna(v) else '' for v in values[1:]])
    output.seek(0)
    return output


def check_schema(cur):
    cur.execute('SELECT to_regclass(%s)', (f'{SCHEMA}.{TABLE}',))
    if cur.fetchone()[0] is None:
        raise RuntimeError(f'Missing table {SCHEMA}.{TABLE}; create it first')
    cur.execute('''SELECT column_name, is_nullable FROM information_schema.columns
                   WHERE table_schema=%s AND table_name=%s''', (SCHEMA, TABLE))
    cols = dict(cur.fetchall())
    for col in COLUMNS:
        if col not in cols:
            raise RuntimeError(f'Missing DB column: {col}')
    for col in [dest for _, dest in MEASURES]:
        if cols[col] != 'YES':
            raise RuntimeError(f'Column {col} is NOT NULL; nullable observations cannot be imported safely')
    # Inbound foreign keys and custom triggers could make DELETE/INSERT unsafe.
    cur.execute('''SELECT conrelid::regclass::text, conname FROM pg_constraint
                   WHERE contype='f' AND confrelid=%s::regclass''', (f'{SCHEMA}.{TABLE}',))
    inbound = cur.fetchall()
    if inbound:
        raise RuntimeError(f'Inbound foreign keys detected; replacement requires manual migration: {inbound}')
    cur.execute('''SELECT tgname FROM pg_trigger WHERE tgrelid=%s::regclass AND NOT tgisinternal''',
                (f'{SCHEMA}.{TABLE}',))
    triggers = [r[0] for r in cur.fetchall()]
    if triggers:
        raise RuntimeError(f'Custom triggers detected; manual review required: {triggers}')


def verify(cur, table, df):
    names = sql.SQL(', ').join(sql.Identifier(c) for c in COLUMNS)
    cur.execute(sql.SQL('SELECT COUNT(*), COUNT(DISTINCT observation_time_utc), MIN(observation_time_utc), MAX(observation_time_utc) FROM {}').format(table))
    count, distinct, low, high = cur.fetchone()
    if count != len(df) or distinct != len(df):
        raise RuntimeError(f'Count mismatch: rows={count}, distinct={distinct}, expected={len(df)}')
    if low != df['UTC Time'].iloc[0].to_pydatetime() or high != df['UTC Time'].iloc[-1].to_pydatetime():
        raise RuntimeError('UTC min/max mismatch')
    for src, dest in MEASURES:
        cur.execute(sql.SQL('SELECT COUNT(*) FROM {} WHERE {} IS NULL').format(table, sql.Identifier(dest)))
        if cur.fetchone()[0] != int(df[src].isna().sum()):
            raise RuntimeError(f'NULL mismatch for {dest}')
    cur.execute(sql.SQL('SELECT {} FROM {} ORDER BY observation_time_utc').format(names, table))
    for i, db_row in enumerate(cur):
        r = df.iloc[i]
        if db_row[0] != r['UTC Time'].to_pydatetime():
            raise RuntimeError(f'Timestamp mismatch row {i + 1}')
        for j, src in enumerate(['City', 'Country code', 'timezone'], 1):
            if db_row[j] != r[src]:
                raise RuntimeError(f'Metadata mismatch row {i + 1}: {src}')
        for j, (src, _) in enumerate(MEASURES, 4):
            a, b = db_row[j], r[src]
            if pd.isna(b):
                if a is not None:
                    raise RuntimeError(f'NULL mismatch row {i + 1}: {src}')
            elif a is None or not math.isclose(a, float(b), rel_tol=1e-12, abs_tol=1e-10):
                raise RuntimeError(f'Measurement mismatch row {i + 1}: {src}')
    print(f'[VERIFY] {count:,} rows; {distinct:,} unique UTC; NULL counts and every CSV field match')


def connect():
    if not os.getenv('PGDATABASE') or not os.getenv('PGUSER'):
        raise RuntimeError('Set PGDATABASE and PGUSER in PowerShell first')
    return psycopg2.connect(host=os.getenv('PGHOST', 'localhost'),
                            port=os.getenv('PGPORT', '5432'),
                            dbname=os.environ['PGDATABASE'], user=os.environ['PGUSER'],
                            password=os.getenv('PGPASSWORD'), connect_timeout=10)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--apply', action='store_true', help='Create persistent backup and transactionally replace table')
    p.add_argument('--csv', type=Path, default=CSV_FILE, help='Validated v2 CSV path')
    args = p.parse_args()
    df = load_csv(args.csv)
    if not args.apply:
        print('[DRY RUN] CSV valid. No database connection or changes. Use --apply when ready.')
        return
    target = sql.Identifier(SCHEMA, TABLE)
    backup_name = 'environmental_observations_backup_' + datetime.now(timezone.utc).strftime('%Y%m%d_%H%M%S_%f')
    backup = sql.Identifier(SCHEMA, backup_name)
    conn = connect()
    try:
        # Transaction 1: backup is committed independently, before any changes to target.
        with conn:
            with conn.cursor() as cur:
                cur.execute(sql.SQL('LOCK TABLE {} IN SHARE ROW EXCLUSIVE MODE').format(target))
                check_schema(cur)
                cur.execute(sql.SQL('SELECT COUNT(*) FROM {}').format(target))
                old_count = cur.fetchone()[0]
                if old_count != 30329:
                    raise RuntimeError(f'Expected existing 30,329 rows, found {old_count}; stop for manual review')
                cur.execute(sql.SQL('CREATE TABLE {} AS TABLE {} WITH DATA').format(backup, target))
                cur.execute(sql.SQL('SELECT COUNT(*) FROM {}').format(backup))
                if cur.fetchone()[0] != old_count:
                    raise RuntimeError('Backup row count mismatch')
                cur.execute(sql.SQL('COMMENT ON TABLE {} IS %s').format(backup),
                            (f'Pre-v2 snapshot of {SCHEMA}.{TABLE}, {old_count} rows; restore manually if needed',))
        print(f'[BACKUP] Committed {SCHEMA}.{backup_name}: {old_count:,} rows')
        # Transaction 2: staging, verification, delete+insert and post-write verification.
        with conn:
            with conn.cursor() as cur:
                cur.execute(sql.SQL('LOCK TABLE {} IN EXCLUSIVE MODE').format(target))
                check_schema(cur)
                cur.execute(sql.SQL('SELECT COUNT(*) FROM {}').format(target))
                if cur.fetchone()[0] != old_count:
                    raise RuntimeError('Target changed since backup; rollback')
                # Compare full snapshots, not just counts: no intervening edits allowed.
                cur.execute(sql.SQL('''SELECT EXISTS (
                    (SELECT * FROM {} EXCEPT ALL SELECT * FROM {})
                    UNION ALL
                    (SELECT * FROM {} EXCEPT ALL SELECT * FROM {})
                )''').format(target, backup, backup, target))
                if cur.fetchone()[0]:
                    raise RuntimeError('Target differs from committed backup; rollback')
                cur.execute(sql.SQL('CREATE TEMP TABLE env_v2_stage (LIKE {} INCLUDING DEFAULTS INCLUDING CONSTRAINTS) ON COMMIT DROP').format(target))
                names = sql.SQL(', ').join(sql.Identifier(c) for c in COLUMNS)
                copy_sql = sql.SQL("COPY env_v2_stage ({}) FROM STDIN WITH (FORMAT CSV, NULL '')").format(names)
                cur.copy_expert(copy_sql.as_string(conn), copy_stream(df))
                print('[STAGING] COPY completed; verifying all rows...')
                verify(cur, sql.Identifier('env_v2_stage'), df)
                cur.execute(sql.SQL('DELETE FROM {}').format(target))
                cur.execute(sql.SQL('INSERT INTO {} ({}) SELECT {} FROM env_v2_stage').format(target, names, names))
                print('[TARGET] Replacement staged; verifying all rows...')
                verify(cur, target, df)
        print(f'[SUCCESS] COMMIT: {len(df):,} rows in {SCHEMA}.{TABLE}')
        print(f'[BACKUP] Previous {old_count:,} rows preserved in {SCHEMA}.{backup_name}')
    finally:
        conn.close()


if __name__ == '__main__':
    main()
