import sharp from 'sharp'; import fs from 'node:fs';
const svg = fs.readFileSync('public/favicon.svg');
await sharp(svg).resize(180,180).png().toFile('public/apple-touch-icon.png');
await sharp(svg).resize(192,192).png().toFile('public/icons/icon-192.png');
await sharp(svg).resize(512,512).png().toFile('public/icons/icon-512.png');
const maskable = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 80 80"><rect width="80" height="80" fill="#2f49f5"/><g transform="translate(20 20) scale(1.0)"><path d="M20 5.5c1.9 8.2 4.6 11.5 14 14.5-9.4 3-12.1 6.3-14 14.5-1.9-8.2-4.6-11.5-14-14.5 9.4-3 12.1-6.3 14-14.5Z" fill="#f3f4ee"/><circle cx="31.2" cy="8.8" r="3.3" fill="#ff6a3d"/></g></svg>`;
await sharp(Buffer.from(maskable)).resize(512,512).png().toFile('public/icons/icon-maskable-512.png');
console.log('icons done');
