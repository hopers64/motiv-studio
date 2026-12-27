import { expect, test } from '@playwright/test';
import fs from 'node:fs';

test('photo editor: adjust, text, crop, history, save, reopen and export', async ({ page }) => {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto('/photo');
  const canvas = page.locator('.photo-canvas');
  await expect(canvas).toBeVisible();
  await page.evaluate(() => document.fonts.ready);
  const first = await canvas.evaluate((element: HTMLCanvasElement) => element.toDataURL('image/png'));

  await page.locator('.tool-button', { hasText: 'Фильтры' }).click();
  await page.locator('.filter-card', { hasText: 'Золотой час' }).click();
  await expect(page.locator('.filter-card', { hasText: 'Золотой час' })).toHaveAttribute('aria-pressed', 'true');
  await page.waitForTimeout(150);
  const filtered = await canvas.evaluate((element?: HTMLCanvasElement) => element?.toDataURL('image/png'));
  expect(filtered).not.toBe(first);

  const compare = page.locator('.editor-compare');
  await compare.click();
  await expect(compare).toHaveAttribute('aria-pressed', 'true');
  await expect(page.locator('.stage-size')).toContainText('исходник');
  await compare.click();

  await page.locator('.tool-button', { hasText: 'Основы' }).click();
  await page.locator('.basics-tab', { hasText: 'Кадр' }).click();
  await page.locator('.aspect-button', { hasText: '4:5' }).click();
  await expect(page.locator('.stage-size')).toContainText('512 × 640');

  await page.locator('.basics-tab', { hasText: 'Текст' }).click();
  await page.locator('.panel-section .btn--primary', { hasText: 'Добавить текст' }).click();
  await expect(page.locator('.stage-size')).toContainText('слоёв: 1');
  await page.locator('.editor-history button').first().click();
  await expect(page.locator('.stage-size')).not.toContainText('слоёв: 1');
  await page.locator('.editor-history button').nth(1).click();
  await expect(page.locator('.stage-size')).toContainText('слоёв: 1');

  // Undo/redo intentionally drops the active selection, so pick the restored layer again.
  await page.locator('.basics-tab', { hasText: 'Слои' }).click();
  await page.locator('.layer-row__main').first().click();
  await page.locator('#text-layer-content').fill('привет, лето');
  await page.locator('.segmented--three button', { hasText: 'Onest' }).click();
  await page.locator('.layer-editor .switch-row input').check();
  await page.waitForTimeout(150);
  const beforeNudge = await canvas.evaluate((element: HTMLCanvasElement) => element.toDataURL('image/png'));
  await canvas.focus();
  await page.keyboard.press('ArrowLeft');
  await page.keyboard.press('ArrowUp');
  await page.waitForTimeout(150);
  const afterNudge = await canvas.evaluate((element: HTMLCanvasElement) => element.toDataURL('image/png'));
  expect(afterNudge).not.toBe(beforeNudge);

  await page.locator('.editor-save').click();
  await expect(page).toHaveURL(/\/photo\?project=prj_/);
  await expect(page.locator('.toast').last()).toContainText('сохранён');

  await page.reload();
  await expect(page.locator('.photo-canvas')).toBeVisible();
  await expect(page.locator('.stage-size')).toContainText('слоёв: 1');
  await expect(page.locator('.editor-title')).toHaveValue('Новый кадр');

  await page.locator('.editor-bar__right > .btn--primary').click();
  await expect(page.locator('.modal')).toBeVisible();
  const downloadPromise = page.waitForEvent('download');
  await page.locator('.modal .btn--primary').click();
  const download = await downloadPromise;
  const target = await download.path();
  expect(target).toBeTruthy();
  const bytes = fs.readFileSync(target!);
  expect(bytes.length).toBeGreaterThan(10_000);
  expect([...bytes.subarray(0, 8)]).toEqual([137, 80, 78, 71, 13, 10, 26, 10]);

  await page.goto('/projects');
  await expect(page.locator('.project-card')).toHaveCount(1);
  await expect(page.locator('.project-card__title h2')).toHaveText('Новый кадр');
  await page.locator('.project-card__preview').click();
  await expect(page).toHaveURL(/\/photo\?project=prj_/);
  await expect(page.locator('.stage-size')).toContainText('слоёв: 1');
  expect(errors).toEqual([]);
});

test('photo editor: upload a local PNG and export JPG', async ({ page }) => {
  await page.goto('/photo');
  await expect(page.locator('.photo-canvas')).toBeVisible();
  await page.locator('input[type=file]').setInputFiles('e2e/fixtures/sample.png');
  await expect(page.locator('.editor-title')).toHaveValue('sample');
  await expect(page.locator('.stage-size')).toContainText('320 × 240');

  await page.locator('.editor-bar__right > .btn--primary').click();
  await page.locator('.format-option', { hasText: 'JPG' }).click();
  await expect(page.locator('.range-control', { hasText: 'Качество' })).toBeVisible();
  const downloadPromise = page.waitForEvent('download');
  await page.locator('.modal .btn--primary').click();
  const download = await downloadPromise;
  const target = await download.path();
  const bytes = fs.readFileSync(target!);
  expect(download.suggestedFilename()).toMatch(/\.jpg$/);
  expect([...bytes.subarray(0, 3)]).toEqual([255, 216, 255]);
});
