import { expect, type Locator, type Page, type Response } from '@playwright/test';
import type { MassaProfessor } from '../support/massa';

export class CadastroProfessorPage {
  static readonly URL = 'admin/professores/cadastrar';

  readonly titulo: Locator;
  readonly nome: Locator;
  readonly cpf: Locator;
  readonly email: Locator;
  readonly telefone: Locator;
  readonly cep: Locator;
  readonly estado: Locator;
  readonly cidade: Locator;
  readonly bairro: Locator;
  readonly rua: Locator;
  readonly numero: Locator;
  readonly complemento: Locator;
  readonly dataNascimento: Locator;
  readonly formacao: Locator;
  readonly dataContratacao: Locator;
  readonly botaoCadastrar: Locator;

  constructor(readonly page: Page) {
    this.titulo = page.getByText('Cadastrar Professor', { exact: true });
    this.nome = page.getByLabel('Nome Completo');
    this.cpf = page.getByLabel('CPF');
    this.email = page.getByLabel('E-mail');
    this.telefone = page.getByLabel('Telefone');
    this.cep = page.getByLabel('CEP');
    this.estado = page.getByLabel('Estado');
    this.cidade = page.getByLabel('Cidade');
    this.bairro = page.getByLabel('Bairro');
    this.rua = page.getByLabel('Rua');
    this.numero = page.getByLabel('Número');
    this.complemento = page.getByLabel('Complemento');
    this.dataNascimento = page.getByLabel('Data de Nascimento');
    this.formacao = page.getByLabel('Formação');
    this.dataContratacao = page.getByLabel('Data de Contratação');
    this.botaoCadastrar = page.getByRole('button', { name: 'Cadastrar', exact: true });
  }

  async abrir(): Promise<void> {
    await this.page.goto(CadastroProfessorPage.URL);
    await expect(this.titulo).toBeVisible();
  }

  async preencherDadosPessoais(massa: MassaProfessor): Promise<void> {
    await this.nome.fill(massa.nome);
    await this.cpf.fill(massa.cpf);
    await this.email.fill(massa.email);
    await this.telefone.fill(massa.telefone);
  }

  async preencherEndereco(massa: MassaProfessor): Promise<void> {
    const { endereco } = massa;
    const consultaCep = this.page.waitForResponse((r) => r.url().includes('viacep.com.br/ws/'));
    await this.cep.fill(endereco.cep);
    await consultaCep;
    await expect(this.estado).not.toHaveValue('');

    await this.estado.fill(endereco.estado);
    await this.cidade.fill(endereco.cidade);
    await this.bairro.fill(endereco.bairro);
    await this.rua.fill(endereco.rua);
    await this.numero.fill(endereco.numero);
    await this.complemento.fill(endereco.complemento);
  }

  async preencherDadosProfissionais(massa: MassaProfessor): Promise<void> {
    await this.dataNascimento.fill(massa.dataNascimento);
    await this.formacao.fill(massa.formacao);
    await this.dataContratacao.fill(massa.dataContratacao);
  }

  async preencher(massa: MassaProfessor): Promise<void> {
    await this.preencherDadosPessoais(massa);
    await this.preencherEndereco(massa);
    await this.preencherDadosProfissionais(massa);
  }

  async cadastrar(): Promise<Response> {
    const respostaPost = this.page.waitForResponse(
      (r) =>
        r.request().method() === 'POST' && new URL(r.url()).pathname.endsWith('/api/professores'),
    );
    await this.botaoCadastrar.click();
    return respostaPost;
  }
}
