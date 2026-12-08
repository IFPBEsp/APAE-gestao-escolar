import type { Page } from '@playwright/test';

export const VIACEP_URL = 'https://viacep.com.br/ws/*/json/';

export type RespostaViaCep = {
  logradouro: string;
  bairro: string;
  localidade: string;
  uf: string;
};

export const RESPOSTA_CEP_ESPERANCA: RespostaViaCep = {
  logradouro: '',
  bairro: 'Centro',
  localidade: 'Esperança',
  uf: 'PB',
};

export async function mockarViaCep(
  page: Page,
  resposta: RespostaViaCep = RESPOSTA_CEP_ESPERANCA,
): Promise<void> {
  await page.route(VIACEP_URL, async (route) => {
    const cep = new URL(route.request().url()).pathname.split('/')[2] ?? '';
    await route.fulfill({
      status: 200,
      contentType: 'application/json; charset=utf-8',
      headers: { 'Access-Control-Allow-Origin': '*' },
      json: {
        cep: `${cep.slice(0, 5)}-${cep.slice(5)}`,
        complemento: '',
        ibge: '',
        gia: '',
        ddd: '83',
        siafi: '',
        ...resposta,
      },
    });
  });
}
