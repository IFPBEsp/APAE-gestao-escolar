# Sessão por cookie HttpOnly e proteção contra CSRF

## Como funciona
- `POST /api/auth/login` valida as credenciais e responde com `Set-Cookie: apae_session=<JWT>`.
  O token **não** vai mais no corpo da resposta, e o frontend não o guarda em `localStorage`, `sessionStorage` nem em cookie criado por JavaScript.
- Atributos do cookie: `HttpOnly`, `SameSite=Strict`, `Path=/gestao-escolar` (context-path da API), `Max-Age` igual à validade do JWT e `Secure` controlado por `AUTH_COOKIE_SECURE` (definir `true` em produção/HTTPS).
- `GET /api/auth/me` devolve `email`, `role` e `id` a partir da sessão. O frontend e o `proxy.ts` do Next usam essa rota; o papel nunca vem de dado gravável pelo cliente.
- `POST /api/auth/logout` responde com o mesmo cookie expirado (`Max-Age=0`, mesmos atributos da criação).
- A API continua aceitando `Authorization: Bearer` (usado por testes e integrações). Autorização sempre usa o papel assinado dentro do JWT.

## Proteção contra CSRF
1. `SameSite=Strict`: o navegador não envia o cookie em requisições originadas de outro site.
2. Verificação de `Origin` no `JwtAuthFilter`: quando a autenticação veio do cookie e o método altera estado (POST, PUT, PATCH, DELETE), se o cabeçalho `Origin` vier e não estiver na lista de origens permitidas (`WebConfig.ALLOWED_ORIGINS`), a resposta é 403.
3. O CORS só libera origens explícitas, com `allowCredentials(true)`.

## Limitação conhecida
O JWT é sem estado: o logout remove o cookie do navegador, mas o token continua válido até expirar se tiver sido copiado antes. Invalidar no servidor exigiria uma lista de tokens revogados.

## Ambiente local
Ao rodar o Next em desenvolvimento, defina `BACKEND_URL` apontando para a API (por exemplo `http://localhost:8081`), pois o `proxy.ts` consulta `/auth/me` no backend.
