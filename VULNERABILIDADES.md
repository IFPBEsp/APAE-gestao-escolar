# Relatório de Revisão de Dependências e Vulnerabilidades - APAE Gestão Escolar

## 1. Frontend (app/package.json)
- **Status:** Consolidado via `pnpm-lock.yaml` (0 vulnerabilidades).
- **Versões Efetivas:**
  - `axios`: 1.21.0
  - `next`: 16.4.1
  - `nanoid`: 3.3.18
  - `sharp`: 0.35.5
  - `postcss`: 8.5.18
  - `brace-expansion`: 2.0.2
  - `minimatch`: 9.0.6

## 2. Backend (api/pom.xml)
- **Parent:** Spring Boot 3.5.14
- **Dependências Corrigidas:** Jackson 2.21.7, Guava 33.7.2-jre, BouncyCastle 1.85, Snappy-Java 1.1.10.9.
- **Exceções em .trivyignore:**
  - `CVE-2026-47884` exp:2027-05-31 (XsltView - Medium)
  - `CVE-2026-47890` exp:2027-05-31 (SSE - Low)
  *Justificativa:* Sem patch OSS na linha 6.2.x (exige Spring 7). A aplicação não utiliza estas funcionalidades.

## 3. Validação de Imagens (Trivy Scan)
- As imagens finais foram validadas via `trivy image`. O pacote `zlib1g` foi corrigido com a atualização da imagem base para a versão mais recente da Distroless.
