import { expect, type Locator, type Page } from '@playwright/test';

export class ListagemTurmasPage {
  static readonly URL = /\/admin\/turmas\/?$/;

  readonly titulo: Locator;
  readonly busca: Locator;

  constructor(readonly page: Page) {
    this.titulo = page.getByRole('heading', { name: 'Gerenciar Turmas', exact: true });
    this.busca = page.getByPlaceholder('Buscar...');
  }

  async aguardarCarregar(): Promise<void> {
    await this.page.waitForURL(ListagemTurmasPage.URL);
    await expect(this.titulo).toBeVisible();
  }

  async buscar(nome: string): Promise<void> {
    await this.busca.fill(nome);
  }

  cartao(nome: string): Locator {
    return this.page
      .locator('div')
      .filter({ has: this.page.getByRole('heading', { name: nome, exact: true }) })
      .filter({ hasText: 'Turno:' })
      .last();
  }
}
