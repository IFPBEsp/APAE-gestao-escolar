import { expect, test } from '@playwright/test';
import { CadastroProfessorPage } from './pages/CadastroProfessorPage';
import { cpfEhValido, formatarCpf, gerarRunId, massaProfessor } from './support/massa';
import { mockarViaCep } from './support/viacep';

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
});
