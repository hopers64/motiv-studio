import { chromium } from '@playwright/test';
import { mkdirSync, unlinkSync } from 'node:fs';
import sharp from 'sharp';

// Captures the final review set from the production build. Run `pnpm build` first
// and keep a preview server on 127.0.0.1:4173, or pass BASE_URL.
const base = process.env.BASE_URL || 'http://127.0.0.1:4173';
const out = 'docs/screenshots';
// The host also runs a desktop web-assistant badge at the physical bottom-right
// corner. Capture a taller viewport and trim the last 84 px, so review images
// contain exactly the designed page and none of the host overlay.
const CROP_BOTTOM = 84;
mkdirSync(out, { recursive: true });
const browser = await chromium.launch({ args: ['--no-sandbox', '--autoplay-policy=no-user-gesture-required'] });

async function open(path, viewport = { width: 1440, height: 950 }) {
  const context = await browser.newContext({
    viewport: { width: viewport.width, height: viewport.height + CROP_BOTTOM },
    locale: 'ru-RU',
    serviceWorkers: 'block'
  });
  const page = await context.newPage();
  await page.goto(`${base}${path}`, { waitUntil: 'domcontentloaded' });
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(1400);
  return { context, page };
}

async function shot(page, path) {
  const temp = `${path}.full.png`;
  await page.screenshot({ path: temp });
  const meta = await sharp(temp).metadata();
  await sharp(temp)
    .extract({ left: 0, top: 0, width: meta.width, height: meta.height - CROP_BOTTOM })
    .toFile(path);
  unlinkSync(temp);
}

async function dismissToast(page) {
  const close = page.locator('.toast__close').first();
  if (await close.count()) await close.click().catch(() => undefined);
  await page.waitForTimeout(200);
}

{
  const { context, page } = await open('/');
  await shot(page, `${out}/01-home.png`);
  await page.locator('.tool-spot--video').scrollIntoViewIfNeeded();
  await page.waitForTimeout(900);
  await page.locator('.tool-spot--video').screenshot({ path: `${out}/02-video-story.png` });
  await page.locator('.moods-section').scrollIntoViewIfNeeded();
  await page.waitForTimeout(900);
  await shot(page, `${out}/03-templates-story.png`);
  await context.close();
}

{
  const { context, page } = await open('/photo');
  await page.locator('.face-status--ready').waitFor({ state: 'visible', timeout: 35_000 });
  await page.locator('.retouch-auto').click();
  await page.waitForTimeout(2600);
  await dismissToast(page);
  await shot(page, `${out}/04-photo-editor.png`);
  await page.locator('.retouch-cat', { hasText: 'Взгляд' }).click();
  await page.locator('.retouch-tool', { hasText: 'Цвет глаз' }).click();
  await page.locator('.tone-swatch[title="Голубой"]').click();
  await page.waitForTimeout(1800);
  await shot(page, `${out}/14-retouch-eyes.png`);
  await page.locator('.tool-button', { hasText: 'Эффекты' }).click();
  await page.locator('.effect-recipe', { hasText: 'Киноплёнка' }).click();
  await page.waitForTimeout(1800);
  await shot(page, `${out}/15-effects.png`);
  await context.close();
}

{
  const { context, page } = await open('/video');
  await page.locator('.video-loading').waitFor({ state: 'detached', timeout: 15_000 });
  await page.locator('.timeline-frames img').first().waitFor({ state: 'visible', timeout: 15_000 });
  await page.locator('.tool-button', { hasText: 'Титры' }).click();
  await page.locator('.video-templates .template-mini-button').first().click();
  await dismissToast(page);
  await page.waitForTimeout(500);
  await shot(page, `${out}/05-video-editor.png`);
  await context.close();
}

{
  const { context, page } = await open('/templates');
  await page.waitForTimeout(1000);
  await shot(page, `${out}/06-templates.png`);
  await context.close();
}

{
  const { context, page } = await open('/pricing');
  await page.waitForTimeout(900);
  await shot(page, `${out}/07-pricing.png`);
  await context.close();
}

{
  const { context, page } = await open('/android');
  await shot(page, `${out}/08-android.png`);
  await page.locator('.android-hero__visual').screenshot({ path: `${out}/09-android-concept.png` });
  await context.close();
}

{
  const { context, page } = await open('/features');
  await shot(page, `${out}/10-features.png`);
  await context.close();
}

{
  const { context, page } = await open('/', { width: 390, height: 844 });
  await shot(page, `${out}/11-home-mobile.png`);
  await context.close();
}

{
  const { context, page } = await open('/photo', { width: 390, height: 844 });
  await page.locator('.face-status--ready').waitFor({ state: 'visible', timeout: 35_000 });
  await page.locator('.retouch-auto').click();
  await page.waitForTimeout(2400);
  await dismissToast(page);
  await shot(page, `${out}/12-photo-editor-mobile.png`);
  await context.close();
}

{
  const { context, page } = await open('/templates', { width: 390, height: 844 });
  await shot(page, `${out}/13-templates-mobile.png`);
  await context.close();
}

await browser.close();
console.log(`screenshots saved to ${out}`);
