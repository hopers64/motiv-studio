import sharp from 'sharp'; import fs from 'node:fs';
fs.mkdirSync('e2e/fixtures',{recursive:true});
const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="320" height="240" viewBox="0 0 320 240"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2f49f5"/><stop offset="0.55" stop-color="#ff6a3d"/><stop offset="1" stop-color="#f7e77a"/></linearGradient></defs><rect width="320" height="240" fill="url(#g)"/><circle cx="220" cy="80" r="44" fill="#f7e77a"/><path d="M0 196L92 102L150 164L198 124L320 232V240H0Z" fill="#111a16" opacity="0.82"/><text x="24" y="48" font-family="Arial" font-weight="700" font-size="23" fill="#f3f4ee">МОТИВ · sample</text></svg>`;
await sharp(Buffer.from(svg)).png().toFile('e2e/fixtures/sample.png');
console.log('fixture ready');
