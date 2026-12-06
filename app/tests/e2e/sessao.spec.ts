import { expect, test } from '@playwright/test';
import { e2eEnv } from './support/env';

test.describe('sessão autenticada', () => {
  test('o navegador não guarda token nem papel em storage ou cookie legível', async ({ page }) => {
    await page.goto('admin');
    await expect(page).toHaveURL(/\/admin/);

    const storages = await page.evaluate(() => ({
      local: JSON.stringify(localStorage),
      session: JSON.stringify(sessionStorage),
      cookies: document.cookie,
    }));

    expect(storages.local).not.toMatch(/token|role|usuarioLogado/i);
    expect(storages.session).not.toMatch(/token|role/i);
    expect(storages.cookies).not.toMatch(/apae_session|token|role/i);
  });

  test('logout remove o cookie de sessão e bloqueia a área administrativa', async ({ page }) => {
    await page.goto('admin');
    await expect(page).toHaveURL(/\/admin/);

    const resposta = await page.request.post(`${e2eEnv.apiURL}/auth/logout`);
    expect(resposta.status()).toBe(204);

    const cookies = await page.context().cookies();
    expect(cookies.find((c) => c.name === 'apae_session')).toBeUndefined();

    await page.goto('admin');
    await expect(page).toHaveURL(/tipo=admin/);
  });
});

test.describe('sem sessão', () => {
  test.use({ storageState: { cookies: [], origins: [] } });

  test('cookies token/role forjados no navegador não liberam /admin', async ({ page }) => {
    await page.context().addCookies([
      { name: 'token', value: 'forjado', url: e2eEnv.baseURL },
      { name: 'role', value: 'ADMIN', url: e2eEnv.baseURL },
    ]);

    await page.goto('admin');
    await expect(page).toHaveURL(/tipo=admin/);
  });
});
