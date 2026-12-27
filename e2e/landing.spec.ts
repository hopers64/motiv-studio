import { expect, test } from '@playwright/test';

test('landing: hero comparison, mood switch and key sections work', async ({ page }) => {
  const errors: string[] = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto('/');
  await expect(page).toHaveTitle(/МОТИВ/);
  await expect(page.locator('h1')).toContainText('Кадр, который');
  const width = await page.evaluate(() => [document.documentElement.scrollWidth, window.innerWidth]);
  expect(width[0]).toBeLessThanOrEqual(width[1]);

  const slider = page.locator('.hero-photo__range');
  expect(await slider.inputValue()).toBe('38');
  await slider.focus();
  await page.keyboard.press('ArrowRight');
  await page.keyboard.press('ArrowRight');
  expect(Number(await slider.inputValue())).toBeGreaterThan(38);

  const mono = page.locator('.mood-button', { hasText: 'Ч/Б' });
  await mono.click();
  await expect(mono).toHaveAttribute('aria-pressed', 'true');
  await expect(page.locator('.hero-photo__label--after')).toContainText('Ч/Б');

  await page.locator('.tool-spot--video').scrollIntoViewIfNeeded();
  await expect(page.locator('.tool-spot--video h3')).toBeVisible();
  await expect(page.locator('.tool-spot--video')).toContainText('Ритм, титры и настроение');
  await expect(page.locator('.tool-spot--video .tool-spot__copy')).toBeVisible();

  await page.locator('.pillars-section, .values-section').first().scrollIntoViewIfNeeded();
  await expect(page.locator('.value-row')).toHaveCount(4);
  await page.locator('.final-cta').scrollIntoViewIfNeeded();
  await expect(page.locator('.final-cta h2')).toContainText('Дайте ей мотив');
  expect(errors).toEqual([]);
});

test('templates: filter, search and open a template in the editor', async ({ page }) => {
  await page.goto('/templates');
  await expect(page.locator('.template-card')).toHaveCount(11);
  await page.locator('.filter-chip', { hasText: 'Еда' }).click();
  await expect(page.locator('.template-card')).toHaveCount(2);
  await page.getByPlaceholder(/Найти шаблон/).fill('кофе');
  await expect(page.locator('.template-card')).toHaveCount(1);
  await expect(page.locator('.template-card h2')).toHaveText('Ещё одну');
  await page.locator('.template-card__open').click();
  await expect(page).toHaveURL(/\/photo\?template=coffee-club$/);
  await expect(page.locator('.editor-title')).toHaveValue('Ещё одну');
  await expect(page.locator('.photo-canvas')).toBeVisible();
});

test.describe('mobile layout', () => {
  test.use({ viewport: { width: 390, height: 844 } });

  test('mobile: menu dialog, no horizontal overflow, editor tool rail fits', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('h1')).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
    await page.locator('.menu-toggle').click();
    const dialog = page.locator('#mobile-menu');
    await expect(dialog).toBeVisible();
    await expect(page.locator('.menu-toggle')).toHaveAttribute('aria-expanded', 'true');
    await dialog.getByRole('link', { name: /Возможности/ }).click();
    await expect(page).toHaveURL(/\/features$/);
    await expect(dialog).not.toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
    await page.goto('/');
    await page.locator('.menu-toggle').click();
    await page.keyboard.press('Escape');
    await expect(dialog).not.toBeVisible();

    await page.goto('/photo');
    await expect(page.locator('.photo-canvas')).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
    const rail = page.locator('.tool-rail');
    const metrics = await rail.evaluate((element) => ({ scrollWidth: element.scrollWidth, clientWidth: element.clientWidth }));
    expect(metrics.scrollWidth).toBeLessThanOrEqual(metrics.clientWidth + 1);
    // A fresh portrait opens in the new 1.0 retouch mode.
    await expect(page.locator('.tool-button.is-active')).toContainText('Ретушь');
  });
});
