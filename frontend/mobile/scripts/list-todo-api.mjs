import { readdir, readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', 'src');
async function walk(dir) {
  const items = await readdir(dir, { withFileTypes: true });
  const files = await Promise.all(
    items.map((item) => {
      const file = path.join(dir, item.name);
      return item.isDirectory() ? walk(file) : [file];
    }),
  );
  return files.flat();
}

const entries = [];
for (const file of await walk(root)) {
  if (!/\.(ts|tsx|js|jsx)$/.test(file)) continue;
  const lines = (await readFile(file, 'utf8')).split(/\r?\n/);
  lines.forEach((line, index) => {
    if (line.includes('TODO(api)'))
      entries.push(`${path.relative(path.dirname(root), file)}:${index + 1}: ${line.trim()}`);
  });
}
console.log(entries.length ? entries.join('\n') : 'No TODO(api) markers found.');
