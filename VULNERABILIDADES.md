# Relatório de Revisão de Dependências e Vulnerabilidades - APAE Gestão Escolar

## Backend (api/pom.xml)
- **Spring Boot Parent:** Atualizado para `3.5.14`.
- **Spring Framework:** Atualizado via `<spring-framework.version>` para `6.2.19`, corrigindo as vulnerabilidades `CVE-2024-38816`, `CVE-2024-38819`, `CVE-2026-41842` e `CVE-2026-41845`.
- **Dependências Gerenciadas:** Tomcat (`10.1.59`), Jackson (`2.21.7`), PostgreSQL (`42.7.12`), Guava (`33.7.2-jre`), BouncyCastle (`1.85`), Minio (`8.6.0`), Snappy-Java (`1.1.10.9`).
- **Exceções Mantidas em .trivyignore:**
  - `CVE-2026-47884`: Vulnerabilidade em XsltView no spring-webmvc. Sem correção na linha 6.x (exige Spring 7). A aplicação atua estritamente como API REST JSON e não utiliza renderização XsltView.
  - `CVE-2026-47890`: Vulnerabilidade em SSE com view rendering no spring-webmvc. Sem correção na linha 6.x (exige Spring 7). A aplicação não utiliza SSE com view.
  - **Critério de Reavaliação:** As exceções acima (`CVE-2026-47884` e `CVE-2026-47890`) devem ser reavaliadas e removidas do `.trivyignore` quando houver migração para a linha Spring Boot 4.x / Spring Framework 7.x, ou caso seja lançado backport OSS na linha 6.2.x.

## Frontend (app/package.json)
- **Overrides e Atualizações:** `axios`, `next`, `nanoid`, `sharp`, `postcss`, `form-data`, `brace-expansion`, `minimatch`, `lodash`, `source-map-js`, `js-yaml`, `picomatch`.

| Pacote | Versão Afetada | Versão Corrigida | CVEs | Decisão |
| --- | --- | --- | --- | --- |
| next | 16.1.5 | ^16.4.1 | CVE-2026-75604, GHSA-2464-fhr4-w9xw, CVE-2026-44573, CVE-2026-44574, etc. | Atualizado em `dependencies` e fixado via `overrides` |
| axios | 1.12.2 | ^1.21.0 | CVE-2026-25639, CVE-2026-42033, CVE-2026-44486, etc. | Atualizado em `dependencies` e fixado via `overrides` |
| nanoid | 3.3.11 | ^3.3.18 | CVE-2026-67213, CVE-2026-67214, CVE-2026-73086 | Fixado via `overrides` |
| postcss | 8.4.38 | ^8.5.18 | CVE-2026-45623, CVE-2026-73646 | Atualizado em `devDependencies` |
| sharp | 0.34.5 | ^0.35.5 | GHSA-f88m-g3jw-g9cj, GHSA-rgj7-g3m4-5g8c, etc. | Fixado via `overrides` |
| lodash | 4.17.23 | ^4.18.0 | CVE-2026-4800 | Fixado via `overrides` |
| minimatch | 9.0.5 | ^9.0.6 | CVE-2026-26996, CVE-2026-27903 | Fixado via `overrides` |
| form-data | 4.0.4 | ^4.0.6 | CVE-2026-12143 | Fixado via `overrides` |
| js-yaml | 4.1.1 | ^4.3.2 | CVE-2026-59869, CVE-2026-84375 | Fixado via `overrides` |
| source-map-js | 1.2.1 | ^1.2.2 | CVE-2026-93749 | Fixado via `overrides` |
| brace-expansion | 2.0.2 | ^2.0.2 | CVE-2026-102276 | Fixado via `overrides` (restrição para a versão corrigida) |
| picomatch | 2.3.1 | ^2.3.2 | CVE-2026-33671 | Fixado via `overrides` |
