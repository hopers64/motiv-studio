import fs from 'node:fs';
import path from 'node:path';

// The full Solar collection is ~10 MB of JSON. Ship only the icons the UI uses.
const source = JSON.parse(fs.readFileSync('node_modules/@iconify-json/solar/icons.json', 'utf8'));
const allNames = new Set([...Object.keys(source.icons), ...Object.keys(source.aliases ?? {})]);

function walk(dir) {
  const result = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) result.push(...walk(full));
    else if (/\.(tsx?|mjs)$/.test(entry.name)) result.push(full);
  }
  return result;
}

const used = new Set();
for (const file of walk('src')) {
  const text = fs.readFileSync(file, 'utf8');
  for (const match of text.matchAll(/['"]([a-z0-9]+(?:-[a-z0-9]+)*-(?:bold|bold-duotone|duotone))['"]/g)) {
    if (allNames.has(match[1])) used.add(match[1]);
  }
}

const icons = {};
const aliases = {};
for (const name of [...used].sort()) {
  if (source.icons[name]) {
    icons[name] = source.icons[name];
  } else {
    const parent = source.aliases[name]?.parent;
    if (parent && source.icons[parent]) {
      icons[parent] = source.icons[parent];
      aliases[name] = { parent };
    }
  }
}

const subset = {
  prefix: 'solar',
  info: source.info,
  lastModified: source.lastModified,
  width: source.width ?? 24,
  height: source.height ?? 24,
  icons,
  aliases,
  ...(source.licenses ? { licenses: source.licenses } : {})
};

fs.writeFileSync(path.join('src', 'lib', 'solar-subset.json'), JSON.stringify(subset));
console.log(`solar subset: ${Object.keys(icons).length} icons (${used.size} used), ${(JSON.stringify(subset).length / 1024).toFixed(1)} KB`);
