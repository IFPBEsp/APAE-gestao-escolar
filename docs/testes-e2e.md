# Execução dos Testes E2E (Playwright)

Este documento explica como executar localmente os testes ponta a ponta (E2E) do frontend da Gestão Escolar, escritos com [Playwright](https://playwright.dev/).

Hoje a suíte cobre os fluxos:

* **CT-PROF-01 — cadastrar professor completo**: login como administrador, preenchimento do formulário de professor, conferência do `POST /professores` e verificação do professor ativo na listagem.
* **CT-TUR-02 — criar turma com professor e dois alunos**: preenchimento do cadastro de turma, conferência do `POST /turmas` e do único `PUT /turmas/<id>/professor/<idProfessor>`, toast, navegação e turma ativa com `2 alunos` na listagem. Ao final a turma é apagada pela API, liberando os alunos.

## 1. Pré-requisitos

* Node.js 18+ e npm.
* Docker 20+ e Java 21 (para subir banco, MinIO e backend).
* Ambiente local da aplicação configurado conforme o [Quick Start do README](../README.md#quick-start).

> **Atenção:** a suíte cria dados reais no banco. Por segurança ela **só roda contra `localhost`**. Nunca aponte os testes para produção.

## 2. Subir a aplicação

Os testes precisam do **frontend** e do **backend** rodando. Na raiz do repositório:

```bash
cp .env.example .env        # apenas na primeira vez
npm --prefix app install    # apenas na primeira vez
npm run dev
```

Aguarde até os dois serviços responderem:

* Frontend: http://localhost:3002/gestao-escolar
* Backend: http://localhost:8081/gestao-escolar/actuator/health

## 3. Instalar o navegador do Playwright

Apenas na primeira vez (ou após atualizar a versão do `@playwright/test`), dentro de `app/`:

```bash
cd app
npx playwright install chromium
```

No Linux, se faltar alguma biblioteca do sistema, use `npx playwright install --with-deps chromium`.

## 4. Executar os testes

Em outro terminal, dentro de `app/`:

```bash
npm run test:e2e
```

O Playwright executa primeiro o projeto `setup` (login do administrador, que salva a sessão em `tests/e2e/.auth/admin.json`) e depois os testes `*.spec.ts` já autenticados.

Variações úteis:

| Comando | Para quê |
|---------|----------|
| `npx playwright test cadastro-professor` | Rodar apenas um arquivo de teste |
| `npx playwright test --headed` | Ver o navegador abrindo durante a execução |
| `npx playwright test --ui` | Modo interativo, com linha do tempo de cada passo |
| `npx playwright test --debug` | Executar passo a passo com o inspetor |

## 5. Ver o relatório

Ao final, um relatório HTML é gerado em `app/playwright-report/`. Para abrir:

```bash
npm run test:e2e:report
```

Em caso de falha, o relatório traz screenshot e *trace* do teste (os arquivos ficam em `app/test-results/`). O trace pode ser aberto pelo próprio relatório ou com `npx playwright show-trace <arquivo>.zip`.

## 6. Configuração (opcional)

Os valores padrão já funcionam com o ambiente local do README. Só é preciso configurar algo se seu ambiente for diferente. Nesse caso, dentro de `app/`:

```bash
cp .env.e2e.example .env.e2e
```

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `E2E_BASE_URL` | `http://localhost:3002/gestao-escolar` | URL do frontend (com o `basePath`) |
| `E2E_API_URL` | `http://localhost:8081/gestao-escolar/api` | URL da API, usada na limpeza dos dados |
| `E2E_USER` | `admin@teste.local` | E-mail do administrador (`ADMIN_EMAIL` da API) |
| `E2E_PASSWORD` | `12345678` | Senha do administrador (`ADMIN_PASS` da API) |
| `E2E_ALLOW_REMOTE` | vazio | `true` libera execução fora de `localhost` (use com cuidado) |

O arquivo `.env.e2e` fica fora do Git.

## 7. Dados de teste

* Cada execução gera um professor único (nome `Professor E2E <id>`, CPF válido e e-mail `@example.test`), então os testes podem ser repetidos sem conflito.
* A consulta de CEP ao ViaCEP é simulada pelo teste, então não depende de internet.
* Ao final, o professor criado é **inativado** pela API. Ele continua no banco como inativo; para limpar tudo, recrie o banco local com `npm run docker:drop` seguido de `npm run db:prepare` (isso apaga **todos** os dados locais).

## 8. Problemas comuns

| Sintoma | Causa provável e solução |
|---------|--------------------------|
| `[E2E] Execução bloqueada: a suíte cria e apaga dados e só roda contra localhost` | `E2E_BASE_URL` ou `E2E_API_URL` aponta para um endereço remoto. Corrija o `.env.e2e`. |
| Falha no teste `login do administrador` | Frontend ou backend fora do ar, ou usuário/senha diferentes de `ADMIN_EMAIL`/`ADMIN_PASS` da API. |
| `net::ERR_CONNECTION_REFUSED` | Algum serviço não está rodando; confira as URLs da seção 2. |
| `Executable doesn't exist` | Navegador não instalado; rode `npx playwright install chromium`. |
