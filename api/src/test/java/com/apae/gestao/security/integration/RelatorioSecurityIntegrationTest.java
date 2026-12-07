package com.apae.gestao.security.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança e autoria dos relatórios (/api/relatorios/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 *
 * Cenário adicional: um relatório do Professor A (Aluno A1, Turma A) e um do
 * Professor B (Aluno B1, Turma B).
 */
class RelatorioSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final UUID REL_A_ID = UUID.fromString("a6000000-0000-4000-8000-000000000001");
    private static final UUID REL_B_ID = UUID.fromString("a6000000-0000-4000-8000-000000000002");
    private static final String ATIVIDADE_A = "Atividade original A";
    private static final String ATIVIDADE_B = "Atividade original B";

    @BeforeEach
    void prepararRelatorios() {
        inserirRelatorio(REL_A_ID, ATIVIDADE_A, ALUNO_A1_ID, PROFESSOR_A_ID, TURMA_A_ID);
        inserirRelatorio(REL_B_ID, ATIVIDADE_B, ALUNO_B1_ID, PROFESSOR_B_ID, TURMA_B_ID);
    }

    // ---- Auxiliares ----

    private void inserirRelatorio(UUID id, String atividades, UUID alunoId, UUID professorId, UUID turmaId) {
        jdbcTemplate.update("INSERT INTO gestao_escolar.relatorios "
                + "(id, atividades, habilidades, estrategias, recursos, created_at, paciente_id, professor_id, turma_id) "
                + "VALUES (?, ?, 'Hab', 'Est', 'Rec', NOW(), ?, ?, ?)",
                id, atividades, alunoId, professorId, turmaId);
    }

    private static String corpo(UUID alunoId, UUID turmaId, UUID professorId, String atividades) {
        return """
                {"atividades":"%s","habilidades":"Hab","estrategias":"Est","recursos":"Rec",\
                "alunoId":"%s","turmaId":"%s","professorId":"%s"}
                """.formatted(atividades, alunoId, turmaId, professorId);
    }

    private ResultActions chamar(HttpMethod metodo, String rota, String token, String corpo) throws Exception {
        MockHttpServletRequestBuilder req = request(metodo, rota)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo);
        if (token != null) {
            req.header(AUTHORIZATION, bearer(token));
        }
        return mockMvc.perform(req);
    }

    private int total() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gestao_escolar.relatorios", Integer.class);
    }

    private String atividadesDe(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT atividades FROM gestao_escolar.relatorios WHERE id = ?", String.class, id);
    }

    private UUID campoUuid(String coluna, UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT " + coluna + " FROM gestao_escolar.relatorios WHERE id = ?", UUID.class, id);
    }

    private void assertSemAlteracao() {
        assertEquals(2, total());
        assertEquals(ATIVIDADE_A, atividadesDe(REL_A_ID));
        assertEquals(ATIVIDADE_B, atividadesDe(REL_B_ID));
        assertEquals(PROFESSOR_A_ID, campoUuid("professor_id", REL_A_ID));
        assertEquals(PROFESSOR_B_ID, campoUuid("professor_id", REL_B_ID));
        assertEquals(ALUNO_A1_ID, campoUuid("paciente_id", REL_A_ID));
        assertEquals(TURMA_A_ID, campoUuid("turma_id", REL_A_ID));
    }

    // ---- Criação ----

    @Test
    @DisplayName("Professor cria relatório para aluno e turma autorizados com autoria da identidade autenticada")
    void professorCriaRelatorioAutorizado() throws Exception {
        chamar(HttpMethod.POST, "/api/relatorios", tokenProfessorA(),
                corpo(ALUNO_A2_ID, TURMA_A_ID, PROFESSOR_A_ID, "Nova atividade"))
                .andExpect(status().isOk());

        assertEquals(3, total());
        UUID autor = jdbcTemplate.queryForObject(
                "SELECT professor_id FROM gestao_escolar.relatorios WHERE atividades = 'Nova atividade'",
                UUID.class);
        assertEquals(PROFESSOR_A_ID, autor);
    }

    @Test
    @DisplayName("Informar outro professorId no corpo não falsifica a autoria na criação")
    void professorIdDoCorpoNaoFalsificaAutoriaNaCriacao() throws Exception {
        chamar(HttpMethod.POST, "/api/relatorios", tokenProfessorA(),
                corpo(ALUNO_A2_ID, TURMA_A_ID, PROFESSOR_B_ID, "Tentativa de autoria"))
                .andExpect(status().isOk());

        UUID autor = jdbcTemplate.queryForObject(
                "SELECT professor_id FROM gestao_escolar.relatorios WHERE atividades = 'Tentativa de autoria'",
                UUID.class);
        assertEquals(PROFESSOR_A_ID, autor);
    }

    @Test
    @DisplayName("Professor não cria relatório em turma que não é dele")
    void professorNaoCriaEmTurmaNaoAutorizada() throws Exception {
        chamar(HttpMethod.POST, "/api/relatorios", tokenProfessorA(),
                corpo(ALUNO_B1_ID, TURMA_B_ID, PROFESSOR_A_ID, "Indevido"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    @Test
    @DisplayName("Professor não cria relatório para aluno de outra turma usando a própria turma")
    void professorNaoCriaParaAlunoForaDaTurma() throws Exception {
        chamar(HttpMethod.POST, "/api/relatorios", tokenProfessorA(),
                corpo(ALUNO_B1_ID, TURMA_A_ID, PROFESSOR_A_ID, "Indevido"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    @Test
    @DisplayName("Combinar aluno da turma A com turma B é rejeitado")
    void combinacaoAlunoTurmaInvalidaERejeitada() throws Exception {
        chamar(HttpMethod.POST, "/api/relatorios", tokenProfessorA(),
                corpo(ALUNO_A1_ID, TURMA_B_ID, PROFESSOR_A_ID, "Indevido"))
                .andExpect(status().isForbidden());
        chamar(HttpMethod.POST, "/api/relatorios", tokenProfessorB(),
                corpo(ALUNO_A1_ID, TURMA_B_ID, PROFESSOR_B_ID, "Indevido"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    // ---- Atualização ----

    @Test
    @DisplayName("Professor edita o próprio relatório e a autoria é mantida mesmo com outro professorId")
    void professorEditaProprioRelatorio() throws Exception {
        chamar(HttpMethod.PUT, "/api/relatorios/" + REL_A_ID, tokenProfessorA(),
                corpo(ALUNO_A1_ID, TURMA_A_ID, PROFESSOR_B_ID, "Atividade atualizada"))
                .andExpect(status().isOk());

        assertEquals("Atividade atualizada", atividadesDe(REL_A_ID));
        assertEquals(PROFESSOR_A_ID, campoUuid("professor_id", REL_A_ID));
        assertEquals(ATIVIDADE_B, atividadesDe(REL_B_ID));
    }

    @Test
    @DisplayName("Professor não edita relatório de outro professor")
    void professorNaoEditaRelatorioDeOutro() throws Exception {
        chamar(HttpMethod.PUT, "/api/relatorios/" + REL_B_ID, tokenProfessorA(),
                corpo(ALUNO_B1_ID, TURMA_B_ID, PROFESSOR_A_ID, "Invasão"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    @Test
    @DisplayName("Atualização não move o relatório para turma fora do acesso")
    void atualizacaoNaoMoveParaTurmaNaoAutorizada() throws Exception {
        chamar(HttpMethod.PUT, "/api/relatorios/" + REL_A_ID, tokenProfessorA(),
                corpo(ALUNO_B1_ID, TURMA_B_ID, PROFESSOR_A_ID, "Mover"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    @Test
    @DisplayName("Atualização não troca o aluno por aluno fora da turma")
    void atualizacaoNaoTrocaParaAlunoForaDaTurma() throws Exception {
        chamar(HttpMethod.PUT, "/api/relatorios/" + REL_A_ID, tokenProfessorA(),
                corpo(ALUNO_B1_ID, TURMA_A_ID, PROFESSOR_A_ID, "Trocar aluno"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    @Test
    @DisplayName("Atualização não combina aluno da turma A com turma B")
    void atualizacaoNaoCombinaAlunoDeTurmaDiferente() throws Exception {
        chamar(HttpMethod.PUT, "/api/relatorios/" + REL_A_ID, tokenProfessorA(),
                corpo(ALUNO_A1_ID, TURMA_B_ID, PROFESSOR_A_ID, "Combinar"))
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    // ---- Exclusão ----

    @Test
    @DisplayName("Professor exclui o próprio relatório")
    void professorExcluiProprioRelatorio() throws Exception {
        chamar(HttpMethod.DELETE, "/api/relatorios/" + REL_A_ID, tokenProfessorA(), "")
                .andExpect(status().isNoContent());
        assertEquals(1, total());
        assertEquals(ATIVIDADE_B, atividadesDe(REL_B_ID));
    }

    @Test
    @DisplayName("Professor não exclui relatório de outro professor")
    void professorNaoExcluiRelatorioDeOutro() throws Exception {
        chamar(HttpMethod.DELETE, "/api/relatorios/" + REL_B_ID, tokenProfessorA(), "")
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    // ---- Consultas do professor ----

    @Test
    @DisplayName("Listagem geral retorna ao professor só os relatórios autorizados")
    void listagemGeralFiltraPorProfessor() throws Exception {
        chamar(HttpMethod.GET, "/api/relatorios", tokenProfessorA(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(REL_A_ID.toString()));

        chamar(HttpMethod.GET, "/api/relatorios", tokenProfessorB(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(REL_B_ID.toString()));
    }

    @Test
    @DisplayName("Consulta por ID: próprio relatório 200, de outro professor 403")
    void consultaPorIdRespeitaAcesso() throws Exception {
        chamar(HttpMethod.GET, "/api/relatorios/" + REL_A_ID, tokenProfessorA(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(REL_A_ID.toString()));
        chamar(HttpMethod.GET, "/api/relatorios/" + REL_B_ID, tokenProfessorA(), "")
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Busca por aluno não expõe relatórios de aluno de outra turma")
    void buscaPorAlunoNaoExpoeRegistrosNaoAutorizados() throws Exception {
        chamar(HttpMethod.GET, "/api/relatorios/alunos/" + ALUNO_A1_ID, tokenProfessorA(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(REL_A_ID.toString()));

        chamar(HttpMethod.GET, "/api/relatorios/alunos/" + ALUNO_B1_ID, tokenProfessorA(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- Administrador ----

    @Test
    @DisplayName("Administrador consulta relatórios institucionalmente (lista, ID e aluno)")
    void administradorConsultaRelatorios() throws Exception {
        chamar(HttpMethod.GET, "/api/relatorios", tokenAdmin(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        chamar(HttpMethod.GET, "/api/relatorios/" + REL_A_ID, tokenAdmin(), "")
                .andExpect(status().isOk());
        chamar(HttpMethod.GET, "/api/relatorios/" + REL_B_ID, tokenAdmin(), "")
                .andExpect(status().isOk());
        chamar(HttpMethod.GET, "/api/relatorios/alunos/" + ALUNO_B1_ID, tokenAdmin(), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Administrador não cria, altera nem exclui relatórios")
    void administradorNaoEscreveRelatorios() throws Exception {
        chamar(HttpMethod.POST, "/api/relatorios", tokenAdmin(),
                corpo(ALUNO_A1_ID, TURMA_A_ID, PROFESSOR_A_ID, "Admin"))
                .andExpect(status().isForbidden());
        chamar(HttpMethod.PUT, "/api/relatorios/" + REL_A_ID, tokenAdmin(),
                corpo(ALUNO_A1_ID, TURMA_A_ID, PROFESSOR_A_ID, "Admin"))
                .andExpect(status().isForbidden());
        chamar(HttpMethod.DELETE, "/api/relatorios/" + REL_A_ID, tokenAdmin(), "")
                .andExpect(status().isForbidden());
        assertSemAlteracao();
    }

    // ---- Autenticação ausente, inválida ou expirada ----

    static Stream<Arguments> rotasRelatorio() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/api/relatorios"),
                Arguments.of(HttpMethod.GET, "/api/relatorios/" + REL_A_ID),
                Arguments.of(HttpMethod.GET, "/api/relatorios/alunos/" + ALUNO_A1_ID),
                Arguments.of(HttpMethod.POST, "/api/relatorios"),
                Arguments.of(HttpMethod.PUT, "/api/relatorios/" + REL_A_ID),
                Arguments.of(HttpMethod.DELETE, "/api/relatorios/" + REL_A_ID));
    }

    private static String corpoPadrao() {
        return corpo(ALUNO_A1_ID, TURMA_A_ID, PROFESSOR_A_ID, "Sem autenticação");
    }

    @ParameterizedTest(name = "401 sem token em {0} {1}")
    @MethodSource("rotasRelatorio")
    void retorna401SemToken(HttpMethod metodo, String rota) throws Exception {
        chamar(metodo, rota, null, corpoPadrao()).andExpect(status().isUnauthorized());
        assertSemAlteracao();
    }

    @ParameterizedTest(name = "401 com token malformado em {0} {1}")
    @MethodSource("rotasRelatorio")
    void retorna401ComTokenMalformado(HttpMethod metodo, String rota) throws Exception {
        chamar(metodo, rota, tokenMalformado(), corpoPadrao()).andExpect(status().isUnauthorized());
        assertSemAlteracao();
    }

    @ParameterizedTest(name = "401 com assinatura inválida em {0} {1}")
    @MethodSource("rotasRelatorio")
    void retorna401ComAssinaturaInvalida(HttpMethod metodo, String rota) throws Exception {
        chamar(metodo, rota, tokenAssinaturaInvalida(PROFESSOR_A_EMAIL, "TEACHER"), corpoPadrao())
                .andExpect(status().isUnauthorized());
        assertSemAlteracao();
    }

    @ParameterizedTest(name = "401 com token expirado em {0} {1}")
    @MethodSource("rotasRelatorio")
    void retorna401ComTokenExpirado(HttpMethod metodo, String rota) throws Exception {
        chamar(metodo, rota, tokenExpirado(PROFESSOR_A_EMAIL, "TEACHER"), corpoPadrao())
                .andExpect(status().isUnauthorized());
        assertSemAlteracao();
    }
}
