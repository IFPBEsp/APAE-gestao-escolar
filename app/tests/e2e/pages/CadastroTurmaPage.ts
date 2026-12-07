import { expect, type Locator, type Page } from '@playwright/test';

export class CadastroTurmaPage {
  static readonly URL = 'admin/turmas/cadastrar';

  readonly titulo: Locator;
  readonly serie: Locator;
  readonly ano: Locator;
  readonly turno: Locator;
  readonly nomeTurma: Locator;
  readonly buscaProfessor: Locator;
  readonly resultadosProfessores: Locator;
  readonly cartaoProfessor: Locator;
  readonly buscaAluno: Locator;
  readonly resultadosAlunos: Locator;
  readonly secaoAlunosNaTurma: Locator;
  readonly botaoSalvar: Locator;

  constructor(readonly page: Page) {
    this.titulo = page.getByRole('heading', { name: 'Nova Turma', exact: true });
    this.serie = page.getByLabel('Série *');
    this.ano = page.getByLabel('Ano de Criação *');
    this.turno = page.getByLabel('Turno *');
    this.nomeTurma = page.getByLabel('Nome da Turma *');
    this.buscaProfessor = page.getByPlaceholder('Buscar professor por nome...');
    this.resultadosProfessores = page.getByRole('region', {
      name: 'Resultados da busca de professores',
    });
    this.cartaoProfessor = page.getByRole('region', {
      name: 'Professor responsável selecionado',
    });
    this.buscaAluno = page.getByLabel('Adicionar Aluno');
    this.resultadosAlunos = page.getByRole('region', {
      name: 'Resultados da busca de alunos',
    });
    this.secaoAlunosNaTurma = page.getByRole('region', {
      name: 'Alunos na Turma',
    });
    this.botaoSalvar = page.getByRole('button', { name: 'Salvar Turma', exact: true });
  }

  async goto(): Promise<void> {
    await this.page.goto(CadastroTurmaPage.URL);
    await expect(this.titulo).toBeVisible();
  }

  async escolherSerie(serie: string): Promise<void> {
    await this.serie.click();
    await this.page.getByRole('option', { name: serie, exact: true }).click();
  }

  async informarAno(ano: string): Promise<void> {
    await this.ano.fill(ano);
  }

  async escolherTurno(turno: string): Promise<void> {
    await this.turno.click();
    await this.page.getByRole('option', { name: turno, exact: true }).click();
  }

  async buscarEEscolherProfessor(nome: string, termoBusca = nome): Promise<void> {
    const termo = termoBusca.trim();
    const respostaBusca = this.page.waitForResponse((r) => {
      const url = new URL(r.url());
      return (
        r.request().method() === 'GET' &&
        url.pathname.endsWith('/professores') &&
        url.searchParams.get('nome') === termo
      );
    });

    await this.buscaProfessor.fill(termo);
    const resposta = await respostaBusca;
    expect(resposta.ok(), `GET /professores falhou com status ${resposta.status()}`).toBe(true);

    const opcao = this.resultadosProfessores.getByText(nome, { exact: true });
    await expect(opcao).toBeVisible();
    await opcao.click();
  }

  async buscarEAdicionarAluno(nome: string, termoBusca = nome): Promise<void> {
    const termo = termoBusca.trim();
    const respostaBusca = this.page.waitForResponse((r) => {
      const url = new URL(r.url());
      return (
        r.request().method() === 'GET' &&
        url.pathname.endsWith('/alunos') &&
        url.searchParams.get('nome') === termo
      );
    });

    await this.buscaAluno.fill(termo);
    const resposta = await respostaBusca;
    expect(resposta.ok(), `GET /alunos falhou com status ${resposta.status()}`).toBe(true);

    const opcao = this.resultadosAlunos.getByText(nome, { exact: true });
    await expect(opcao).toBeVisible();
    await opcao.click();
  }

  async salvar(): Promise<void> {
    await this.botaoSalvar.click();
  }

  async validarNomeGerado(nomeEsperado: string): Promise<void> {
    await expect(this.nomeTurma).toBeDisabled();
    await expect(this.nomeTurma).toHaveValue(nomeEsperado);
  }

  async validarCartaoProfessor(nome: string, email?: string): Promise<void> {
    await expect(this.cartaoProfessor).toBeVisible();
    await expect(this.cartaoProfessor.getByText(nome, { exact: true })).toBeVisible();
    if (email) {
      await expect(this.cartaoProfessor.getByText(email, { exact: true })).toBeVisible();
    }
    await expect(
      this.cartaoProfessor.getByRole('button', { name: `Remover professor ${nome}` }),
    ).toBeVisible();
  }

  async validarAlunosNaTurma(nomes: string[]): Promise<void> {
    await expect(
      this.secaoAlunosNaTurma.getByText(`Alunos na Turma (${nomes.length})`, { exact: true }),
    ).toBeVisible();

    for (const nome of nomes) {
      await expect(this.secaoAlunosNaTurma.getByText(nome, { exact: true })).toBeVisible();
      await expect(
        this.secaoAlunosNaTurma.getByRole('button', { name: `Remover aluno ${nome}` }),
      ).toBeVisible();
    }
  }
}
