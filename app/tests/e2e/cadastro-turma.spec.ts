import { expect, test, type Response } from '@playwright/test';
import { CadastroTurmaPage } from './pages/CadastroTurmaPage';
import { ListagemTurmasPage } from './pages/ListagemTurmasPage';
import { apagarTurma } from './support/cleanup';

const ROTA_PUT_PROFESSOR = /\/api\/turmas\/[^/]+\/professor\/[^/]+$/;

let turmaCriadaId: string | undefined;

test.afterEach(async () => {
  if (!turmaCriadaId) return;
  const id = turmaCriadaId;
  turmaCriadaId = undefined;
  await apagarTurma(id);
});

test('CT-TUR-02 — criar turma com professor e dois alunos', async ({ page }) => {
  const serie = '2° ano';
  const ano = new Date().getFullYear().toString();
  const turno = 'Tarde';
  const nomeEsperado = `${serie} ${turno} - ${ano}`;
  const professor = {
    nome: 'Professor Ficticio Local',
    email: 'professor@teste.local',
  };
  const alunos = ['Aluno E2E A', 'Aluno E2E B'];

  const cadastro = new CadastroTurmaPage(page);
  let professorId = '';
  const alunosIds: string[] = [];

  await test.step('Acessar a tela de cadastro de turma', async () => {
    await cadastro.goto();
  });

  await test.step('Informar série, ano e turno e validar o nome gerado', async () => {
    await cadastro.escolherSerie(serie);
    await cadastro.informarAno(ano);
    await cadastro.escolherTurno(turno);
    await cadastro.validarNomeGerado(nomeEsperado);
  });

  await test.step('Buscar e selecionar o professor responsável', async () => {
    professorId = await cadastro.buscarEEscolherProfessor(professor.nome);
    await cadastro.validarCartaoProfessor(professor.nome, professor.email);
  });

  await test.step('Buscar e adicionar dois alunos à turma', async () => {
    for (const aluno of alunos) {
      alunosIds.push(await cadastro.buscarEAdicionarAluno(aluno));
    }

    await cadastro.validarAlunosNaTurma(alunos);
    await expect(cadastro.botaoSalvar).toBeEnabled();
    await test.info().attach('formulario-turma-preenchido', {
      body: await page.screenshot({ fullPage: true }),
      contentType: 'image/png',
    });
  });

  let nomeCriado = '';

  await test.step('Salvar e conferir o POST, o único PUT de professor, o toast e a navegação', async () => {
    const putsProfessor: Response[] = [];
    page.on('response', (r) => {
      if (r.request().method() === 'PUT' && ROTA_PUT_PROFESSOR.test(new URL(r.url()).pathname)) {
        putsProfessor.push(r);
      }
    });

    const respostaPost = await cadastro.salvar();
    const corpo = await respostaPost.json();
    if (corpo?.id) turmaCriadaId = corpo.id;

    expect(respostaPost.status(), `POST /turmas: ${JSON.stringify(corpo)}`).toBe(201);

    const enviado = respostaPost.request().postDataJSON();
    expect(enviado).toEqual({
      tipo: serie,
      anoCriacao: Number(ano),
      turno,
      ativa: true,
      alunosIds: expect.any(Array),
    });
    expect([...enviado.alunosIds].sort()).toEqual([...alunosIds].sort());

    expect(corpo).toMatchObject({
      id: expect.any(String),
      tipo: serie,
      anoCriacao: Number(ano),
      turno,
      ativa: true,
    });
    expect(corpo.nome).toContain(nomeEsperado);
    nomeCriado = corpo.nome;

    await expect(page.getByText('Turma criada com sucesso!')).toBeVisible();
    await new ListagemTurmasPage(page).aguardarCarregar();

    expect(putsProfessor, 'deve haver exatamente um PUT de professor').toHaveLength(1);
    const [put] = putsProfessor;
    expect(put.status(), `PUT professor: ${await put.text()}`).toBe(200);
    expect(new URL(put.url()).pathname).toMatch(
      new RegExp(`/api/turmas/${corpo.id}/professor/${professorId}$`),
    );
  });

  await test.step('Conferir a turma ativa e com 2 alunos na listagem', async () => {
    const listagem = new ListagemTurmasPage(page);
    await listagem.buscar(nomeCriado);
    const cartao = listagem.cartao(nomeCriado);
    await expect(cartao).toHaveCount(1);
    await expect(cartao.getByText('Ativa', { exact: true })).toBeVisible();
    await expect(cartao.getByText(`${alunos.length} alunos`, { exact: true })).toBeVisible();
    await expect(cartao.getByText(professor.nome, { exact: true })).toBeVisible();
    await expect(cartao.getByText(turno, { exact: true })).toBeVisible();
  });
});
