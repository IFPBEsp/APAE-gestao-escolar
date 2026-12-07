import { expect, type Locator, type Page } from '@playwright/test';

export class ListagemProfessoresPage {
  static readonly URL = /\/admin\/professores\/?$/;

  readonly titulo: Locator;
  readonly busca: Locator;

  constructor(readonly page: Page) {
    this.titulo = page.getByRole('heading', { name: 'Gerenciar Professores' });
    this.busca = page.getByPlaceholder('Buscar Professor...');
  }

  async aguardarCarregar(): Promise<void> {
    await this.page.waitForURL(ListagemProfessoresPage.URL);
    await expect(this.titulo).toBeVisible();
  }

  async buscar(nome: string): Promise<void> {
    const listagem = this.page.waitForResponse(
      (r) =>
        r.request().method() === 'GET' &&
        new URL(r.url()).pathname.endsWith('/api/professores') &&
        new URL(r.url()).searchParams.get('nome') === nome,
    );
    await this.busca.fill(nome);
    await listagem;
  }

  nomeDoCard(nome: string): Locator {
    return this.page.getByRole('heading', { name: nome, exact: true });
  }

  emailDoCard(email: string): Locator {
    return this.page.getByText(email, { exact: true });
  }

  status(texto: 'Ativo' | 'Inativo'): Locator {
    return this.page.getByText(texto, { exact: true });
  }
}
