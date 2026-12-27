import sharp from 'sharp'; import fs from 'node:fs';
const dirs = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
const base='android/app/src/main/res';
fs.mkdirSync(base+'/drawable',{recursive:true});
fs.copyFileSync('public/media/hero-autumn.webp', base+'/drawable/demo_frame.webp');
for (const [d,s] of Object.entries(dirs)) {
 fs.mkdirSync(`${base}/mipmap-${d}`,{recursive:true});
 const rounded = `<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512"><rect width="512" height="512" rx="118" fill="#2f49f5"/><g transform="translate(64 64) scale(9.6)"><path d="M20 5.5c1.9 8.2 4.6 11.5 14 14.5-9.4 3-12.1 6.3-14 14.5-1.9-8.2-4.6-11.5-14-14.5 9.4-3 12.1-6.3 14-14.5Z" fill="#f3f4ee"/><circle cx="31.2" cy="8.8" r="3.3" fill="#ff6a3d"/></g></svg>`;
 const round = `<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512"><circle cx="256" cy="256" r="256" fill="#2f49f5"/><g transform="translate(110 110) scale(7.3)"><path d="M20 5.5c1.9 8.2 4.6 11.5 14 14.5-9.4 3-12.1 6.3-14 14.5-1.9-8.2-4.6-11.5-14-14.5 9.4-3 12.1-6.3 14-14.5Z" fill="#f3f4ee"/><circle cx="31.2" cy="8.8" r="3.3" fill="#ff6a3d"/></g></svg>`;
 await sharp(Buffer.from(rounded)).resize(s,s).png().toFile(`${base}/mipmap-${d}/ic_launcher.png`);
 await sharp(Buffer.from(round)).resize(s,s).png().toFile(`${base}/mipmap-${d}/ic_launcher_round.png`);
}
console.log('android resources done');
