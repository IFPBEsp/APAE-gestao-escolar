import { expect, test } from '@playwright/test';
import { CadastroProfessorPage } from './pages/CadastroProfessorPage';
import { ListagemProfessoresPage } from './pages/ListagemProfessoresPage';
import { inativarProfessor } from './support/cleanup';
import { cpfEhValido, formatarCpf, gerarRunId, massaProfessor } from './support/massa';
import { mockarViaCep } from './support/viacep';

const somenteDigitos = (valor: string) => valor.replace(/\D/g, '');

let professorCriadoId: string | undefined;

test.afterEach(async () => {
  if (!professorCriadoId) return;
  const id = professorCriadoId;
  professorCriadoId = undefined;
  await inativarProfessor(id);
});

test('CT-PROF-01 — cadastrar professor completo', async ({ page }) => {
  const runId = gerarRunId();
  const massa = massaProfessor(runId);
  const cadastro = new CadastroProfessorPage(page);

  expect(cpfEhValido(massa.cpf), `CPF gerado ${massa.cpf} deve ser válido`).toBe(true);

  await test.step('Abrir o formulário de cadastro', async () => {
    await mockarViaCep(page);
    await cadastro.abrir();
  });

  await test.step('Preencher dados pessoais', async () => {
    await cadastro.preencherDadosPessoais(massa);
    await expect(cadastro.cpf).toHaveValue(/^\d{3}\.\d{3}\.\d{3}-\d{2}$/);
    await expect(cadastro.cpf).toHaveValue(formatarCpf(massa.cpf));
    await expect(cadastro.telefone).toHaveValue(massa.telefone);
  });

  await test.step('Preencher endereço com CEP interceptado', async () => {
    await cadastro.preencherEndereco(massa);
    await expect(cadastro.cep).toHaveValue(massa.endereco.cep);
    await expect(cadastro.estado).toHaveValue(massa.endereco.estado);
    await expect(cadastro.cidade).toHaveValue(massa.endereco.cidade);
    await expect(cadastro.bairro).toHaveValue(massa.endereco.bairro);
    await expect(cadastro.rua).toHaveValue(massa.endereco.rua);
    await expect(cadastro.numero).toHaveValue(massa.endereco.numero);
    await expect(cadastro.complemento).toHaveValue(massa.endereco.complemento);
  });

  await test.step('Preencher dados profissionais', async () => {
    await cadastro.preencherDadosProfissionais(massa);
    await expect(cadastro.dataNascimento).toHaveValue(massa.dataNascimento);
    await expect(cadastro.formacao).toHaveValue(massa.formacao);
    await expect(cadastro.dataContratacao).toHaveValue(massa.dataContratacao);
  });

  await test.step('Conferir formulário pronto para cadastrar', async () => {
    await expect(cadastro.botaoCadastrar).toBeEnabled();
    await test.info().attach('formulario-preenchido', {
      body: await page.screenshot({ fullPage: true }),
      contentType: 'image/png',
    });
  });

  await test.step('Cadastrar e conferir o POST', async () => {
    const resposta = await cadastro.cadastrar();
    const corpo = await resposta.json();
    if (corpo?.id) professorCriadoId = corpo.id;

    expect(resposta.status(), `POST /professores: ${JSON.stringify(corpo)}`).toBe(201);

    expect(resposta.request().postDataJSON()).toEqual({
      nome: massa.nome,
      cpf: formatarCpf(massa.cpf),
      email: massa.email,
      telefone: somenteDigitos(massa.telefone),
      endereco: { ...massa.endereco, cep: somenteDigitos(massa.endereco.cep) },
      dataNascimento: massa.dataNascimento,
      formacao: massa.formacao,
      dataContratacao: massa.dataContratacao,
    });

    expect(corpo).toMatchObject({
      id: expect.any(String),
      usuarioId: expect.any(String),
      ativo: true,
      primeiroAcesso: true,
      nome: massa.nome,
      email: massa.email,
      dataNascimento: massa.dataNascimento,
      formacao: massa.formacao,
      dataContratacao: massa.dataContratacao,
      endereco: { ...massa.endereco, cep: somenteDigitos(massa.endereco.cep) },
    });
    expect(somenteDigitos(corpo.cpf)).toBe(massa.cpf);
    expect(somenteDigitos(corpo.telefone)).toBe(somenteDigitos(massa.telefone));
  });

  await test.step('Conferir toast e navegação para a listagem', async () => {
    await expect(page.getByText('Professor cadastrado com sucesso!')).toBeVisible();
    await new ListagemProfessoresPage(page).aguardarCarregar();
  });

  await test.step('Conferir professor ativo na listagem', async () => {
    const listagem = new ListagemProfessoresPage(page);
    await listagem.buscar(massa.nome);
    await expect(listagem.nomeDoCard(massa.nome)).toHaveCount(1);
    await expect(listagem.nomeDoCard(massa.nome)).toBeVisible();
    await expect(listagem.emailDoCard(massa.email)).toBeVisible();
    await expect(listagem.status('Ativo')).toHaveCount(1);
    await expect(listagem.status('Inativo')).toHaveCount(0);
  });
});
