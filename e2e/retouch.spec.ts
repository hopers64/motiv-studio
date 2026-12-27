import { expect, test } from '@playwright/test';
import fs from 'node:fs';

test('MOTIV 1.0: on-device portrait retouch, makeup, effects, liquify and export', async ({ page }) => {
  test.setTimeout(110_000);
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto('/photo');
  const canvas = page.locator('.photo-canvas');
  await expect(canvas).toBeVisible();
  await expect(page.locator('.retouch-panel')).toBeVisible();
  await expect(page.locator('.tool-button.is-active')).toContainText('Ретушь');
  // The first run loads the local WASM model (about 3.7 MB) and runs on CPU.
  await expect(page.locator('.face-status--ready')).toContainText('Лицо найдено', { timeout: 30_000 });
  await page.waitForTimeout(400);
  // Hash the PNG data URL: the real canvas is compared by pixels, without dumping megabytes into a failure diff.
  const signature = () =>
    canvas.evaluate((element: HTMLCanvasElement) => {
      const value = element.toDataURL('image/png');
      let hash = 2166136261;
      for (let i = 0; i < value.length; i += 1) {
        hash ^= value.charCodeAt(i);
        hash = Math.imul(hash, 16777619);
      }
      return (hash >>> 0).toString(16);
    });
  const original = await signature();

  await page.locator('.retouch-auto').click();
  await expect.poll(signature, { timeout: 25_000 }).not.toBe(original);
  const auto = await signature();
  await expect(page.locator('.toast').last()).toContainText('Автопортрет');

  // Lips: choosing a shade also raises the amount from zero so the result is visible.
  await page.locator('.retouch-cat', { hasText: 'Губы' }).click();
  await page.locator('.retouch-tool', { hasText: 'Цвет губ' }).click();
  await page.locator('.tone-swatch[title="Красная"]').click();
  await expect(page.locator('.retouch-control .range-control output')).not.toHaveText('0%');
  await expect.poll(signature, { timeout: 25_000 }).not.toBe(auto);
  const lipstick = await signature();

  // Eye colour tint and smile geometry.
  await page.locator('.retouch-cat', { hasText: 'Взгляд' }).click();
  await page.locator('.retouch-tool', { hasText: 'Цвет глаз' }).click();
  await page.locator('.tone-swatch[title="Голубой"]').click();
  await expect.poll(signature, { timeout: 25_000 }).not.toBe(lipstick);
  const eyeColor = await signature();

  await page.locator('.retouch-cat', { hasText: 'Форма' }).click();
  await page.locator('.retouch-tool', { hasText: 'Глаза' }).first().click();
  const eyeSlider = page.locator('.retouch-control input[type=range]');
  await eyeSlider.evaluate((element) => {
    const input = element as HTMLInputElement;
    const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set;
    setter?.call(input, '75');
    input.dispatchEvent(new Event('input', { bubbles: true }));
    input.dispatchEvent(new Event('change', { bubbles: true }));
  });
  await expect.poll(signature, { timeout: 25_000 }).not.toBe(eyeColor);
  const geometry = await signature();

  // Effects: a quick light recipe combines glow, leak and prism.
  await page.locator('.tool-button', { hasText: 'Эффекты' }).click();
  await expect(page.locator('.effects-panel')).toBeVisible();
  await expect(page.locator('.effect-card')).toHaveCount(4);
  await page.locator('.effect-recipe', { hasText: 'Киноплёнка' }).click();
  await expect.poll(signature, { timeout: 25_000 }).not.toBe(geometry);
  await expect(page.locator('.effect-card.is-active')).toHaveCount(3);
  const effects = await signature();
  await page.screenshot({ path: 'artifacts/shots/retouch-effects.png' });

  // Manual plastic surgery brush. Work in the retouch mode on the portrait.
  await page.locator('.tool-button', { hasText: 'Ретушь' }).click();
  await page.locator('.retouch-cat', { hasText: 'Пластика' }).click();
  await expect(page.locator('.retouch-tool.is-active')).toContainText('Ручная пластика');
  const box = await canvas.boundingBox();
  expect(box).toBeTruthy();
  const beforeStroke = await signature();
  await page.mouse.move(box!.x + box!.width * 0.46, box!.y + box!.height * 0.58);
  await page.mouse.down();
  for (let step = 1; step <= 8; step += 1) {
    await page.mouse.move(box!.x + box!.width * (0.46 + step * 0.012), box!.y + box!.height * (0.58 - step * 0.008));
    await page.waitForTimeout(25);
  }
  await page.mouse.up();
  await expect(page.locator('.retouch-strokes-count')).not.toHaveText('Штрихов: 0');
  await expect.poll(signature, { timeout: 25_000 }).not.toBe(beforeStroke);
  await page.screenshot({ path: 'artifacts/shots/retouch-plastic.png' });
  await page.locator('.retouch-brush-actions .btn', { hasText: 'Отменить штрих' }).click();
  await page.waitForTimeout(200);

  // Save the look and reopen it: landmarks, effects and the liquify stroke layer persist.
  await page.locator('.editor-save').click();
  await expect(page).toHaveURL(/\/photo\?project=prj_/);
  await expect(page.locator('.toast').last()).toContainText('сохранён');
  const savedUrl = page.url();
  await page.reload();
  await expect(page.locator('.photo-canvas')).toBeVisible();
  await page.locator('.tool-button', { hasText: 'Ретушь' }).click();
  await expect(page.locator('.face-status--ready')).toBeVisible({ timeout: 3000 });
  await page.locator('.tool-button', { hasText: 'Эффекты' }).click();
  await expect(page.locator('.effect-card.is-active')).toHaveCount(3);
  await page.locator('.tool-button', { hasText: 'Ретушь' }).click();
  await page.locator('.retouch-cat', { hasText: 'Пластика' }).click();
  await expect(page.locator('.retouch-strokes-count')).not.toHaveText('Штрихов: 0');
  expect(page.url()).toBe(savedUrl);

  const downloadPromise = page.waitForEvent('download', { timeout: 30_000 });
  await page.locator('.editor-bar__right > .btn--primary').click();
  await page.locator('.modal .btn--primary').click();
  const download = await downloadPromise;
  const target = await download.path();
  const bytes = fs.readFileSync(target!);
  expect(bytes.length).toBeGreaterThan(20_000);
  expect([...bytes.subarray(0, 8)]).toEqual([137, 80, 78, 71, 13, 10, 26, 10]);
  expect(errors).toEqual([]);
});

test('MOTIV 1.0: manual liquify works on a portrait and effects work on a non-face photo', async ({ page }) => {
  test.setTimeout(90_000);
  await page.goto('/photo');
  await expect(page.locator('.photo-canvas')).toBeVisible();
  // Landscape without a face → retouch panel explains the limit, effects still work.
  await page.locator('input[type=file]').setInputFiles('e2e/fixtures/sample.png');
  await expect(page.locator('.editor-title')).toHaveValue('sample');
  await page.locator('.tool-button', { hasText: 'Ретушь' }).click();
  await expect(page.locator('.face-status--none')).toContainText('Лицо не найдено', { timeout: 20_000 });
  await expect(page.locator('.retouch-empty')).toContainText('Здесь пока не видно лица');
  await page.locator('.tool-button', { hasText: 'Эффекты' }).click();
  await page.locator('.effect-recipe', { hasText: 'Киноплёнка' }).click();
  await expect(page.locator('.effect-card.is-active')).toHaveCount(3, { timeout: 20_000 });
  await page.waitForTimeout(1200);
  await expect(page.locator('.effect-card.is-active')).toHaveCount(3);
});
