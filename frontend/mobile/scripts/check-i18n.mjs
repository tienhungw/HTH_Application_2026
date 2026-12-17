import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', 'src', 'constants', 'locales');
const vi = JSON.parse(await readFile(path.join(root, 'vi.json'), 'utf8'));
const en = JSON.parse(await readFile(path.join(root, 'en.json'), 'utf8'));
function keys(value, prefix = '') {
  return Object.entries(value).flatMap(([key, item]) => {
    const next = prefix ? `${prefix}.${key}` : key;
    return item && typeof item === 'object' && !Array.isArray(item) ? keys(item, next) : [next];
  });
}
const viKeys = keys(vi);
const enKeys = new Set(keys(en));
const missing = viKeys.filter((key) => !enKeys.has(key));
if (missing.length) {
  console.error(`en.json is missing ${missing.length} key(s):\n${missing.join('\n')}`);
  process.exitCode = 1;
} else {
  console.log(`en.json contains all ${viKeys.length} vi.json keys.`);
}
