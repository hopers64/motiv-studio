import { expect, test } from '@playwright/test';
import fs from 'node:fs';

test('video editor: load, play, title, trim, export WebM and save project', async ({ page }) => {
  test.setTimeout(90_000);
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto('/video');
  await expect(page.locator('.video-loading')).toHaveCount(0, { timeout: 10_000 });
  await expect(page.locator('.video-time span')).toContainText('0:05.1');
  await expect(page.locator('.timeline-frames img').first()).toBeVisible({ timeout: 10_000 });

  await page.locator('.play-button').click();
  await expect
    .poll(async () => {
      const [minutes, seconds] = (await page.locator('.video-time strong').innerText()).split(':');
      return Number(minutes) * 60 + Number(seconds);
    })
    .toBeGreaterThan(0.2);
  await page.locator('.play-button').click();
  await page.waitForTimeout(200);

  await page.locator('.filter-card', { hasText: 'Золотой час' }).click();
  await page.locator('.tool-button', { hasText: 'Титры' }).click();
  await page.locator('.video-templates .template-mini-button').first().click();
  await expect(page.locator('.layer-actions')).toBeVisible();
  await page.locator('.panel-section .btn--primary', { hasText: 'Добавить титр' }).click();
  await page.locator('#video-title-content').fill('моё лето');
  await expect(page.locator('.video-timeline__hint')).toContainText('Титров на дорожке: 3');

  await page.locator('.tool-button', { hasText: 'Обрезка' }).click();
  const ranges = page.locator('.panel-section input[type=range]');
  const setRange = async (index: number, value: string) => {
    await ranges.nth(index).evaluate((element, next) => {
      const input = element as HTMLInputElement;
      const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set;
      setter?.call(input, next);
      input.dispatchEvent(new Event('input', { bubbles: true }));
      input.dispatchEvent(new Event('change', { bubbles: true }));
    }, value);
  };
  await setRange(1, '2.4');
  await setRange(0, '0.5');
  await expect(page.locator('.trim-stats')).toContainText('0:01.9');

  const downloadPromise = page.waitForEvent('download', { timeout: 30_000 });
  await page.locator('.editor-bar__right > .btn--primary').click();
  await expect(page.locator('.modal')).toBeVisible();
  const download = await downloadPromise;
  const target = await download.path();
  const bytes = fs.readFileSync(target!);
  expect(download.suggestedFilename()).toMatch(/\.webm$/);
  expect(bytes.length).toBeGreaterThan(5_000);
  expect([...bytes.subarray(0, 4)]).toEqual([0x1a, 0x45, 0xdf, 0xa3]);
  await expect(page.locator('.modal')).not.toBeVisible({ timeout: 10_000 });

  await page.locator('.editor-save').click();
  await expect(page).toHaveURL(/\/video\?project=prj_/);
  await page.goto('/projects');
  await expect(page.locator('.project-card')).toHaveCount(1);
  await expect(page.locator('.project-card__kind')).toContainText('Видео');
  await page.locator('.project-card__preview').click();
  await expect(page).toHaveURL(/\/video\?project=prj_/);
  await expect(page.locator('.video-loading')).toHaveCount(0, { timeout: 10_000 });
  await expect(page.locator('.video-time span')).toContainText('0:05.1');
  expect(errors).toEqual([]);
});
