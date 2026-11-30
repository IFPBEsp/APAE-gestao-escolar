package com.apae.gestao.security.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança das operações de professores (/api/professores/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 */
class ProfessorSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final String NOVO_EMAIL = "novo.professor@teste.local";

    private static String corpoProfessor(String nome, String cpf, String email) {
        return "{\"nome\":\"" + nome + "\",\"cpf\":\"" + cpf + "\",\"email\":\"" + email + "\","
                + "\"dataContratacao\":\"2026-01-10\",\"formacao\":\"Pedagogia\"}";
    }

    private MockHttpServletRequestBuilder req(HttpMethod metodo, String uri, String token) {
        MockHttpServletRequestBuilder builder = request(metodo, uri)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpoProfessor("Professor Teste", "000.000.003-03", NOVO_EMAIL));
        if (token != null) {
            builder.header(AUTHORIZATION, bearer(token));
        }
        return builder;
    }

    private String snapshot() {
        return jdbcTemplate.queryForList("SELECT id, email, cpf, nome_completo, ativo "
                        + "FROM apae_geral.usuarios ORDER BY id").toString()
                + jdbcTemplate.queryForList("SELECT id, usuario_id, formacao "
                        + "FROM gestao_escolar.professores ORDER BY id").toString();
    }

    private Boolean usuarioAtivo(String email) {
        return jdbcTemplate.queryForObject(
                "SELECT ativo FROM apae_geral.usuarios WHERE email = ?", Boolean.class, email);
    }

    // ---------- Endpoints protegidos ----------

    private static Stream<Arguments> endpointsAdministrativos() {
        return Stream.of(
                Arguments.of(HttpMethod.POST, "/api/professores"),
                Arguments.of(HttpMethod.PUT, "/api/professores/" + PROFESSOR_A_ID),
                Arguments.of(HttpMethod.PATCH, "/api/professores/" + PROFESSOR_A_ID + "/inativar"),
                Arguments.of(HttpMethod.PATCH, "/api/professores/" + PROFESSOR_A_ID + "/ativar"),
                Arguments.of(HttpMethod.GET, "/api/professores"),
                Arguments.of(HttpMethod.GET, "/api/professores/completo?id=" + PROFESSOR_A_ID));
    }

    private static Stream<Arguments> todosEndpoints() {
        return Stream.concat(endpointsAdministrativos(), Stream.of(
                Arguments.of(HttpMethod.GET, "/api/professores/" + PROFESSOR_A_ID),
                Arguments.of(HttpMethod.GET, "/api/professores/me/dashboard")));
    }

    // ---------- Administrador ----------

    @Test
    @DisplayName("Admin cadastra professor")
    void adminCadastraProfessor() throws Exception {
        mockMvc.perform(req(HttpMethod.POST, "/api/professores", tokenAdmin()))
                .andExpect(status().isCreated());

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM apae_geral.usuarios WHERE email = ?", Integer.class, NOVO_EMAIL));
        assertEquals(3, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gestao_escolar.professores", Integer.class));
    }

    @Test
    @DisplayName("Admin atualiza professor")
    void adminAtualizaProfessor() throws Exception {
        mockMvc.perform(request(HttpMethod.PUT, "/api/professores/" + PROFESSOR_A_ID)
                        .header(AUTHORIZATION, bearer(tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoProfessor("Professor A Atualizado", "000.000.001-01", PROFESSOR_A_EMAIL)))
                .andExpect(status().isOk());

        assertEquals("Professor A Atualizado", jdbcTemplate.queryForObject(
                "SELECT nome_completo FROM apae_geral.usuarios WHERE email = ?",
                String.class, PROFESSOR_A_EMAIL));
    }

    @Test
    @DisplayName("Admin inativa e ativa professor")
    void adminInativaEAtivaProfessor() throws Exception {
        mockMvc.perform(request(HttpMethod.PATCH, "/api/professores/" + PROFESSOR_A_ID + "/inativar")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());
        assertEquals(Boolean.FALSE, usuarioAtivo(PROFESSOR_A_EMAIL));

        mockMvc.perform(request(HttpMethod.PATCH, "/api/professores/" + PROFESSOR_A_ID + "/ativar")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());
        assertEquals(Boolean.TRUE, usuarioAtivo(PROFESSOR_A_EMAIL));
    }

    @Test
    @DisplayName("Admin lista e consulta professores")
    void adminListaEConsulta() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/professores")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(request(HttpMethod.GET, "/api/professores/" + PROFESSOR_A_ID)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        mockMvc.perform(request(HttpMethod.GET, "/api/professores/completo?id=" + PROFESSOR_A_ID)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());
    }

    // ---------- Professor ----------

    @ParameterizedTest(name = "Professor recebe 403 em {0} {1}")
    @MethodSource("endpointsAdministrativos")
    @DisplayName("Professor recebe 403 nas operações administrativas e o banco não muda")
    void professorRecebe403(HttpMethod metodo, String uri) throws Exception {
        String antes = snapshot();

        mockMvc.perform(req(metodo, uri, tokenProfessorA()))
                .andExpect(status().isForbidden());

        assertEquals(antes, snapshot());
    }

    @Test
    @DisplayName("Professor consulta o próprio cadastro resumido")
    void professorConsultaPropriosDados() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/professores/" + PROFESSOR_A_ID)
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Dashboard do professor A retorna somente dados do professor A")
    void dashboardProfessorA() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/professores/me/dashboard")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.professorId").value(PROFESSOR_A_ID.toString()))
                .andExpect(jsonPath("$.nome").value("Professor A"))
                .andExpect(jsonPath("$.totalTurmasAtivas").value(1))
                .andExpect(jsonPath("$.totalAlunosAtivos").value(2));
    }

    @Test
    @DisplayName("Dashboard do professor B retorna somente dados do professor B")
    void dashboardProfessorB() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/professores/me/dashboard")
                        .header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.professorId").value(PROFESSOR_B_ID.toString()))
                .andExpect(jsonPath("$.nome").value("Professor B"))
                .andExpect(jsonPath("$.totalTurmasAtivas").value(1))
                .andExpect(jsonPath("$.totalAlunosAtivos").value(2));
    }

    @Test
    @DisplayName("Admin não acessa o dashboard de professor")
    void adminNaoAcessaDashboard() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/professores/me/dashboard")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isForbidden());
    }

    // ---------- Autenticação ----------

    @ParameterizedTest(name = "401 sem credencial válida em {0} {1}")
    @MethodSource("todosEndpoints")
    @DisplayName("401 sem token, com token malformado, expirado ou de assinatura inválida")
    void autenticacaoInvalidaRecebe401(HttpMethod metodo, String uri) throws Exception {
        String antes = snapshot();
        List<String> tokens = java.util.Arrays.asList(
                null,
                tokenMalformado(),
                tokenExpirado(ADMIN_EMAIL, "ADMIN"),
                tokenAssinaturaInvalida(ADMIN_EMAIL, "ADMIN"));

        for (String token : tokens) {
            mockMvc.perform(req(metodo, uri, token))
                    .andExpect(status().isUnauthorized());
        }

        assertEquals(antes, snapshot());
    }
}
