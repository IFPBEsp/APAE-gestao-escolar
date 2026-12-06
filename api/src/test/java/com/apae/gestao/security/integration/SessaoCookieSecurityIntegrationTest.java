package com.apae.gestao.security.integration;

import com.apae.gestao.security.AuthCookieService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Sessão por cookie HttpOnly")
class SessaoCookieSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final String ORIGEM_PERMITIDA = "http://localhost:3000";
    private static final String ORIGEM_DESCONHECIDA = "https://site-malicioso.example";

    private Cookie sessao(String token) {
        return new Cookie(AuthCookieService.COOKIE_NAME, token);
    }

    @Test
    @DisplayName("GET /api/auth/me devolve a identidade do administrador a partir do cookie")
    void meAdministrador() throws Exception {
        mockMvc.perform(get("/api/auth/me").cookie(sessao(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.email").value(ADMIN_EMAIL));
    }

    @Test
    @DisplayName("GET /api/auth/me devolve o id do professor a partir do cookie")
    void meProfessor() throws Exception {
        mockMvc.perform(get("/api/auth/me").cookie(sessao(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TEACHER"))
                .andExpect(jsonPath("$.email").value(PROFESSOR_A_EMAIL))
                .andExpect(jsonPath("$.id").value(PROFESSOR_A_ID.toString()));
    }

    @Test
    @DisplayName("GET /api/auth/me sem sessão retorna 401")
    void meSemSessao() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/auth/me com cookie expirado, malformado ou de assinatura inválida retorna 401")
    void meComCookieInvalido() throws Exception {
        mockMvc.perform(get("/api/auth/me").cookie(sessao(tokenExpirado(ADMIN_EMAIL, "ADMIN"))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").cookie(sessao(tokenMalformado())))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").cookie(sessao(tokenAssinaturaInvalida(ADMIN_EMAIL, "ADMIN"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("O papel de autorização vem do JWT, nunca de cookie 'role' enviado pelo cliente")
    void cookieRoleForjadoNaoConcedeAcesso() throws Exception {
        mockMvc.perform(get("/api/professores")
                        .cookie(new Cookie("token", "forjado"), new Cookie("role", "ADMIN")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/professores").cookie(sessao(tokenProfessorA())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Rota protegida aceita a sessão só pelo cookie, sem header Authorization")
    void rotaProtegidaComCookie() throws Exception {
        mockMvc.perform(get("/api/turmas").cookie(sessao(tokenAdmin())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/turmas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Authorization Bearer continua sendo aceito")
    void bearerContinuaValendo() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("POST com sessão em cookie e Origin desconhecido é negado (CSRF)")
    void postComOrigemDesconhecidaEhNegado() throws Exception {
        mockMvc.perform(post("/api/turmas")
                        .cookie(sessao(tokenAdmin()))
                        .header("Origin", ORIGEM_DESCONHECIDA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST com sessão em cookie e Origin permitido passa pela verificação de CSRF")
    void postComOrigemPermitidaPassa() throws Exception {
        int status = mockMvc.perform(post("/api/turmas")
                        .cookie(sessao(tokenAdmin()))
                        .header("Origin", ORIGEM_PERMITIDA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @Test
    @DisplayName("POST /api/auth/logout expira o cookie com os mesmos atributos da criação")
    void logoutExpiraCookie() throws Exception {
        mockMvc.perform(post("/api/auth/logout").header("Origin", ORIGEM_PERMITIDA).cookie(sessao(tokenAdmin())))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("apae_session=;")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/gestao-escolar")));
    }

    @Test
    @DisplayName("POST /api/auth/logout funciona mesmo sem sessão (idempotente)")
    void logoutSemSessao() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent());
    }
}
