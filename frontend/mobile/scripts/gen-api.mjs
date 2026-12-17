#!/usr/bin/env node
/**
 * Sinh kiểu TypeScript từ Swagger của từng service backend: src/types/api/<service>.ts (KHÔNG sửa tay).
 *
 *   npm run gen:api
 *
 * Mặc định đọc http://localhost:<cổng> (cổng mở bằng docker-compose.override.yml ở gốc repo, xem
 * docker-compose.override.example.yml): auth 8081, user 8082, social 8083, club 8084, device 8085, running 8086,
 * route 8087 (/openapi.json). Đổi host: API_DOCS_HOST=http://192.168.1.10 npm run gen:api.
 * Không mở cổng được: lấy file JSON bằng cách khác (ví dụ docker compose exec ... curl) vào một thư mục rồi
 * OPENAPI_DIR=<thư mục> npm run gen:api (thư mục chứa auth.json, user.json, ...).
 */
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import openapiTS, { astToString } from 'openapi-typescript';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const OUT_DIR = join(ROOT, 'src', 'types', 'api');
const HOST = (process.env.API_DOCS_HOST ?? 'http://localhost').replace(/\/+$/, '');
const OPENAPI_DIR = process.env.OPENAPI_DIR;

const SERVICES = [
  { name: 'auth', port: 8081, path: '/v3/api-docs' },
  { name: 'user', port: 8082, path: '/v3/api-docs' },
  { name: 'social', port: 8083, path: '/v3/api-docs' },
  { name: 'club', port: 8084, path: '/v3/api-docs' },
  { name: 'device', port: 8085, path: '/v3/api-docs' },
  { name: 'running', port: 8086, path: '/v3/api-docs' },
  { name: 'route', port: 8087, path: '/openapi.json' },
];

const HEADER = (source) => `/**\n * File SINH TỰ ĐỘNG bằng \`npm run gen:api\` từ ${source}. KHÔNG sửa tay.\n */\n\n`;

async function loadSpec(service) {
  if (OPENAPI_DIR) {
    const file = join(resolve(OPENAPI_DIR), `${service.name}.json`);
    return { spec: JSON.parse(await readFile(file, 'utf8')), source: `${service.name}.json` };
  }
  const url = `${HOST}:${service.port}${service.path}`;
  const res = await fetch(url, { signal: AbortSignal.timeout(15_000) });
  if (!res.ok) {
    throw new Error(`HTTP ${res.status}`);
  }
  return { spec: await res.json(), source: `${service.name} (cổng ${service.port}${service.path})` };
}

await mkdir(OUT_DIR, { recursive: true });
let failed = 0;
for (const service of SERVICES) {
  try {
    const { spec, source } = await loadSpec(service);
    // Bỏ servers của Swagger: app luôn gọi qua EXPO_PUBLIC_API_URL
    spec.servers = [];
    const ast = await openapiTS(spec, { alphabetize: true });
    await writeFile(join(OUT_DIR, `${service.name}.ts`), HEADER(source) + astToString(ast), 'utf8');
    console.log(`ok   ${service.name} -> src/types/api/${service.name}.ts`);
  } catch (e) {
    failed += 1;
    console.error(
      `FAIL ${service.name}: ${e instanceof Error ? e.message : e} (backend đang chạy và đã mở cổng chưa?)`,
    );
  }
}
process.exit(failed ? 1 : 0);
