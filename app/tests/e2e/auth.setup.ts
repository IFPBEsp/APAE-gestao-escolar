import { expect, test as setup } from '@playwright/test';
import { ADMIN_STORAGE_STATE, e2eEnv } from './support/env';

setup('login do administrador', async ({ page }) => {
  await page.goto('login?tipo=admin');

  await page.getByPlaceholder('exemplo@apae.org.br').fill(e2eEnv.user);
  await page.getByPlaceholder('Sua senha').fill(e2eEnv.password);
  await page.getByRole('button', { name: 'Entrar' }).click();

  await page.waitForURL(/\/admin(\/|$|\?)/);

  const cookies = await page.context().cookies();
  const sessao = cookies.find((c) => c.name === 'apae_session');
  expect(sessao?.value).toBeTruthy();
  expect(sessao?.httpOnly).toBe(true);
  expect(cookies.find((c) => c.name === 'token')).toBeUndefined();
  expect(cookies.find((c) => c.name === 'role')).toBeUndefined();
  expect(await page.evaluate(() => localStorage.getItem('token'))).toBeNull();
  expect(await page.evaluate(() => sessionStorage.getItem('token'))).toBeNull();
  expect(await page.evaluate(() => document.cookie)).not.toContain('apae_session');

  await page.context().storageState({ path: ADMIN_STORAGE_STATE });
});
