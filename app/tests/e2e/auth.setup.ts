import { expect, test as setup } from '@playwright/test';
import { ADMIN_STORAGE_STATE, e2eEnv } from './support/env';

setup('login do administrador', async ({ page }) => {
  await page.goto('login?tipo=admin');

  await page.getByPlaceholder('exemplo@apae.org.br').fill(e2eEnv.user);
  await page.getByPlaceholder('Sua senha').fill(e2eEnv.password);
  await page.getByRole('button', { name: 'Entrar' }).click();

  await page.waitForURL(/\/admin(\/|$|\?)/);

  const cookies = await page.context().cookies();
  expect(cookies.find((c) => c.name === 'token')?.value).toBeTruthy();
  expect(cookies.find((c) => c.name === 'role')?.value).toBe('ADMIN');
  expect(await page.evaluate(() => localStorage.getItem('token'))).toBeTruthy();

  await page.context().storageState({ path: ADMIN_STORAGE_STATE });
});
