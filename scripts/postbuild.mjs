import { copyFileSync, writeFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

// GitHub Pages has no SPA rewrite. Serving the same shell as 404.html lets
// BrowserRouter resolve deep links on first load.
const dist = resolve('dist');
const index = resolve(dist, 'index.html');
if (!existsSync(index)) {
  console.error('dist/index.html не найден — сначала выполните vite build');
  process.exit(1);
}
copyFileSync(index, resolve(dist, '404.html'));
writeFileSync(resolve(dist, '.nojekyll'), '');
console.log('postbuild: 404.html and .nojekyll are ready');
