import { expect, test } from '@playwright/test';
import { CadastroTurmaPage } from './pages/CadastroTurmaPage';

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
    await cadastro.buscarEEscolherProfessor(professor.nome);
    await cadastro.validarCartaoProfessor(professor.nome, professor.email);
  });

  await test.step('Buscar e adicionar dois alunos à turma', async () => {
    for (const aluno of alunos) {
      await cadastro.buscarEAdicionarAluno(aluno);
    }

    await cadastro.validarAlunosNaTurma(alunos);
    await expect(cadastro.botaoSalvar).toBeEnabled();
    await test.info().attach('formulario-turma-preenchido', {
      body: await page.screenshot({ fullPage: true }),
      contentType: 'image/png',
    });
  });
});
