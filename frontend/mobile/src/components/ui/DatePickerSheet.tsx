import { useEffect, useMemo, useRef, useState } from 'react';
import { FlatList, Pressable, StyleSheet, View, type ListRenderItemInfo } from 'react-native';
import { useTranslation } from 'react-i18next';
import { fonts, fontSizes, radius, sizes, spacing } from '@/constants/theme';
import { Button } from './Button';
import { Sheet } from './Sheet';
import { Text } from './Text';
import { useTheme } from '@/hooks/useTheme';

/**
 * Chọn ngày bằng Sheet + 3 cột cuộn ngày / tháng / năm (không dùng thư viện date picker).
 * value / onConfirm dạng "YYYY-MM-DD". minYear..maxYear giới hạn cột năm; ngày tự cắt theo số ngày của tháng.
 * Không kiểm tra nghiệp vụ (tuổi): màn gọi tự kiểm.
 */
export type DatePickerSheetProps = {
  visible: boolean;
  value: string | null;
  /** Ngày hiện ra khi chưa có value. */
  initial: string;
  minYear: number;
  maxYear: number;
  title?: string;
  onConfirm: (value: string) => void;
  onClose: () => void;
  testID?: string;
};

type Parts = { y: number; m: number; d: number };

const ROW_HEIGHT = 44;
const VISIBLE_ROWS = 5;
const pad = (n: number) => String(n).padStart(2, '0');

export const daysInMonth = (y: number, m: number) => new Date(y, m, 0).getDate();

export function parseIsoDate(value: string | null | undefined): Parts | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value ?? '');
  if (!match) {
    return null;
  }
  const [y, m, d] = [Number(match[1]), Number(match[2]), Number(match[3])];
  return m >= 1 && m <= 12 && d >= 1 && d <= daysInMonth(y, m) ? { y, m, d } : null;
}

export const toIsoDate = ({ y, m, d }: Parts) => `${y}-${pad(m)}-${pad(d)}`;

/** "2003-08-15" → "15/08/2003". */
export function formatIsoDate(value: string | null | undefined): string {
  const p = parseIsoDate(value);
  return p ? `${pad(p.d)}/${pad(p.m)}/${p.y}` : '';
}

const range = (from: number, to: number) => Array.from({ length: to - from + 1 }, (_, i) => from + i);

function Column({
  items,
  selected,
  onSelect,
  format,
  label,
  testID,
}: {
  items: number[];
  selected: number;
  onSelect: (v: number) => void;
  format: (v: number) => string;
  label: string;
  testID: string;
}) {
  const styles = useStyles();
  const list = useRef<FlatList<number>>(null);
  const index = Math.max(0, items.indexOf(selected));

  useEffect(() => {
    list.current?.scrollToOffset({ offset: index * ROW_HEIGHT, animated: false });
  }, [index]);

  const render = ({ item }: ListRenderItemInfo<number>) => {
    const active = item === selected;
    return (
      <Pressable
        accessibilityRole="button"
        accessibilityState={{ selected: active }}
        accessibilityLabel={`${label} ${format(item)}`}
        onPress={() => onSelect(item)}
        style={styles.row}
        testID={`${testID}-${item}`}
      >
        <Text style={[styles.rowText, active && styles.rowTextActive]}>{format(item)}</Text>
      </Pressable>
    );
  };

  return (
    <View style={styles.column}>
      <View pointerEvents="none" style={styles.highlight} />
      <FlatList
        ref={list}
        data={items}
        keyExtractor={String}
        renderItem={render}
        getItemLayout={(_, i) => ({ length: ROW_HEIGHT, offset: ROW_HEIGHT * i, index: i })}
        initialScrollIndex={index}
        showsVerticalScrollIndicator={false}
        snapToInterval={ROW_HEIGHT}
        decelerationRate="fast"
        contentContainerStyle={styles.columnContent}
        onMomentumScrollEnd={(e) => {
          const i = Math.round(e.nativeEvent.contentOffset.y / ROW_HEIGHT);
          const next = items[Math.min(items.length - 1, Math.max(0, i))];
          if (next !== undefined && next !== selected) {
            onSelect(next);
          }
        }}
        testID={testID}
      />
    </View>
  );
}

export function DatePickerSheet({
  visible,
  value,
  initial,
  minYear,
  maxYear,
  title,
  onConfirm,
  onClose,
  testID = 'date-picker',
}: DatePickerSheetProps) {
  const styles = useStyles();
  const { t } = useTranslation();
  const start = parseIsoDate(value) ?? parseIsoDate(initial) ?? { y: maxYear, m: 1, d: 1 };
  const [parts, setParts] = useState<Parts>(start);
  const [openedFor, setOpenedFor] = useState<string | null>(null);

  // Mỗi lần mở lại: bắt đầu từ value hiện tại (không giữ lựa chọn chưa xác nhận lần trước)
  const key = visible ? `${value ?? ''}|${initial}` : null;
  if (key !== openedFor) {
    setOpenedFor(key);
    if (visible) {
      setParts(start);
    }
  }

  const years = useMemo(() => range(minYear, maxYear).reverse(), [minYear, maxYear]);
  const months = useMemo(() => range(1, 12), []);
  const days = useMemo(() => range(1, daysInMonth(parts.y, parts.m)), [parts.y, parts.m]);

  const update = (next: Partial<Parts>) =>
    setParts((p) => {
      const merged = { ...p, ...next };
      return { ...merged, d: Math.min(merged.d, daysInMonth(merged.y, merged.m)) };
    });

  return (
    <Sheet visible={visible} onClose={onClose} title={title} testID={testID}>
      <View style={styles.columns}>
        <Column
          items={days}
          selected={parts.d}
          onSelect={(d) => update({ d })}
          format={pad}
          label={t('datePicker.day')}
          testID={`${testID}-day`}
        />
        <Column
          items={months}
          selected={parts.m}
          onSelect={(m) => update({ m })}
          format={(m) => t('datePicker.monthShort', { month: m })}
          label={t('datePicker.month')}
          testID={`${testID}-month`}
        />
        <Column
          items={years}
          selected={parts.y}
          onSelect={(y) => update({ y })}
          format={String}
          label={t('datePicker.year')}
          testID={`${testID}-year`}
        />
      </View>
      <Button
        title={t('datePicker.confirm')}
        size="lg"
        onPress={() => onConfirm(toIsoDate(parts))}
        testID={`${testID}-confirm`}
      />
    </Sheet>
  );
}

function useStyles() {
  const { colors } = useTheme();
  return StyleSheet.create({
    columns: { flexDirection: 'row', gap: spacing.sm, height: ROW_HEIGHT * VISIBLE_ROWS, marginBottom: spacing.lg },
    column: { flex: 1 },
    columnContent: { paddingVertical: ROW_HEIGHT * Math.floor(VISIBLE_ROWS / 2) },
    highlight: {
      position: 'absolute',
      left: 0,
      right: 0,
      top: ROW_HEIGHT * Math.floor(VISIBLE_ROWS / 2),
      height: ROW_HEIGHT,
      borderRadius: radius.input,
      backgroundColor: colors.primarySoft,
    },
    row: { height: ROW_HEIGHT, alignItems: 'center', justifyContent: 'center', minWidth: sizes.touch },
    rowText: { fontFamily: fonts.regular, fontSize: fontSizes.lg, color: colors.muted },
    rowTextActive: { fontFamily: fonts.semibold, color: colors.primaryDark },
  });
}
