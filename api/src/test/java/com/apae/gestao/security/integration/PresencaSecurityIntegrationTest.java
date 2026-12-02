package com.apae.gestao.security.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.ParameterizedTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.Date;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança das chamadas e presenças (/api/presencas/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 *
 * Cenário adicional: a Turma A tem uma aula em 02/03/2026 e a Turma B em 03/03/2026,
 * cada uma com presenças registradas para os seus dois alunos.
 */
class PresencaSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final UUID AULA_A_ID = UUID.fromString("a6000000-0000-4000-8000-000000000001");
    private static final UUID AULA_B_ID = UUID.fromString("a6000000-0000-4000-8000-000000000002");
    private static final UUID PRESENCA_A1_ID = UUID.fromString("a7000000-0000-4000-8000-000000000001");
    private static final UUID PRESENCA_A2_ID = UUID.fromString("a7000000-0000-4000-8000-000000000002");
    private static final UUID PRESENCA_B1_ID = UUID.fromString("a7000000-0000-4000-8000-000000000003");
    private static final UUID PRESENCA_B2_ID = UUID.fromString("a7000000-0000-4000-8000-000000000004");

    // Todas as datas são dias úteis (o sistema não aceita chamada aos fins de semana)
    private static final String DATA_AULA_A = "2026-03-02";
    private static final String DATA_AULA_B = "2026-03-03";
    private static final String DATA_NOVA = "2026-03-09";
    private static final String DATA_NOVA_2 = "2026-03-16";

    private static final String DESCRICAO_AULA_A = "Aula da turma A";
    private static final String DESCRICAO_AULA_B = "Aula da turma B";

    @BeforeEach
    void prepararPresencas() {
        criarAula(AULA_A_ID, TURMA_A_ID, DATA_AULA_A, DESCRICAO_AULA_A);
        criarAula(AULA_B_ID, TURMA_B_ID, DATA_AULA_B, DESCRICAO_AULA_B);

        registrarPresenca(PRESENCA_A1_ID, AULA_A_ID, ALUNO_A1_ID, false);
        registrarPresenca(PRESENCA_A2_ID, AULA_A_ID, ALUNO_A2_ID, true);
        registrarPresenca(PRESENCA_B1_ID, AULA_B_ID, ALUNO_B1_ID, false);
        registrarPresenca(PRESENCA_B2_ID, AULA_B_ID, ALUNO_B2_ID, true);
    }

    private void criarAula(UUID aulaId, UUID turmaId, String data, String descricao) {
        jdbcTemplate.update("INSERT INTO gestao_escolar.aulas (id, turma_id, data, descricao) "
                + "VALUES (?, ?, ?, ?)", aulaId, turmaId, Date.valueOf(data), descricao);
    }

    private void registrarPresenca(UUID presencaId, UUID aulaId, UUID alunoId, boolean faltou) {
        jdbcTemplate.update("INSERT INTO gestao_escolar.presencas (id, aula_id, paciente_id, faltou) "
                + "VALUES (?, ?, ?, ?)", presencaId, aulaId, alunoId, faltou);
    }

    private static String chamada(UUID turmaId, String data) {
        return "/api/presencas/chamadas/turmas/" + turmaId + "?data=" + data;
    }

    private static String corpoChamada(String descricao, UUID alunoId, String status) {
        return """
                {"descricao": "%s", "presencas": [{"alunoId": "%s", "status": "%s"}]}
                """.formatted(descricao, alunoId, status);
    }

    private int totalAulas() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gestao_escolar.aulas", Integer.class);
    }

    private int totalPresencas() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gestao_escolar.presencas", Integer.class);
    }

    private String descricaoDaAula(UUID aulaId) {
        return jdbcTemplate.queryForObject(
                "SELECT descricao FROM gestao_escolar.aulas WHERE id = ?", String.class, aulaId);
    }

    private boolean faltou(UUID presencaId) {
        return jdbcTemplate.queryForObject(
                "SELECT faltou FROM gestao_escolar.presencas WHERE id = ?", Boolean.class, presencaId);
    }

    private boolean existePresenca(UUID presencaId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gestao_escolar.presencas WHERE id = ?", Integer.class, presencaId) > 0;
    }

    // ---- Professor com vínculo ----

    @Test
    @DisplayName("Professor consulta a chamada da própria turma em uma data válida")
    void professorConsultaChamadaDaPropriaTurma() throws Exception {
        mockMvc.perform(get(chamada(TURMA_A_ID, DATA_AULA_A))
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turmaId").value(TURMA_A_ID.toString()))
                .andExpect(jsonPath("$.descricao").value(DESCRICAO_AULA_A))
                .andExpect(jsonPath("$.listaPresencas.length()").value(2));
    }

    @Test
    @DisplayName("Professor registra a chamada da própria turma em uma data válida")
    void professorRegistraChamadaDaPropriaTurma() throws Exception {
        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_NOVA))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Nova aula A", ALUNO_A1_ID, "FALTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turmaId").value(TURMA_A_ID.toString()))
                .andExpect(jsonPath("$.descricao").value("Nova aula A"))
                .andExpect(jsonPath("$.totalPresentes").value(1));

        assertThat(totalAulas()).isEqualTo(3);
        assertThat(totalPresencas()).isEqualTo(5);
    }

    // ---- Professor sem vínculo ----

    @Test
    @DisplayName("Professor não consulta a chamada de turma não autorizada")
    void professorNaoConsultaChamadaDeTurmaNaoAutorizada() throws Exception {
        mockMvc.perform(get(chamada(TURMA_B_ID, DATA_AULA_B))
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Professor não registra chamada em turma não autorizada e nada é criado nem alterado")
    void professorNaoRegistraChamadaEmTurmaNaoAutorizada() throws Exception {
        // data nova (criaria uma aula)
        mockMvc.perform(post(chamada(TURMA_B_ID, DATA_NOVA))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Tentativa indevida", ALUNO_B1_ID, "FALTA")))
                .andExpect(status().isForbidden());

        // data de aula existente (alteraria a chamada)
        mockMvc.perform(post(chamada(TURMA_B_ID, DATA_AULA_B))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Tentativa indevida", ALUNO_B1_ID, "FALTA")))
                .andExpect(status().isForbidden());

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
        assertThat(descricaoDaAula(AULA_B_ID)).isEqualTo(DESCRICAO_AULA_B);
        assertThat(faltou(PRESENCA_B1_ID)).isFalse();
    }

    // ---- Alteração de chamada existente ----

    @Test
    @DisplayName("Professor altera a chamada existente da própria turma sem criar aula nem presença")
    void professorAlteraChamadaExistenteDaPropriaTurma() throws Exception {
        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_AULA_A))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Aula A revisada", ALUNO_A1_ID, "FALTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Aula A revisada"));

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
        assertThat(descricaoDaAula(AULA_A_ID)).isEqualTo("Aula A revisada");
        assertThat(faltou(PRESENCA_A1_ID)).isTrue();
        assertThat(descricaoDaAula(AULA_B_ID)).isEqualTo(DESCRICAO_AULA_B);
    }

    @Test
    @DisplayName("Professor não registra presença de aluno de outra turma e a tentativa é desfeita")
    void professorNaoRegistraPresencaDeAlunoDeOutraTurma() throws Exception {
        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_NOVA_2))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Aula com aluno de fora", ALUNO_B1_ID, "FALTA")))
                .andExpect(status().isForbidden());

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
    }

    // ---- Exclusão de presença ----

    @Test
    @DisplayName("Professor exclui presença de aula da própria turma")
    void professorExcluiPresencaDaPropriaTurma() throws Exception {
        mockMvc.perform(delete("/api/presencas/" + PRESENCA_A1_ID)
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isNoContent());

        assertThat(existePresenca(PRESENCA_A1_ID)).isFalse();
        assertThat(totalPresencas()).isEqualTo(3);
    }

    @Test
    @DisplayName("Professor não exclui presença de aula de turma não autorizada")
    void professorNaoExcluiPresencaDeTurmaNaoAutorizada() throws Exception {
        mockMvc.perform(delete("/api/presencas/" + PRESENCA_B1_ID)
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        assertThat(existePresenca(PRESENCA_B1_ID)).isTrue();
        assertThat(totalPresencas()).isEqualTo(4);
    }

    @Test
    @DisplayName("Exclusão considera a turma da aula, mesmo que o professor tenha vínculo com o aluno")
    void exclusaoConsideraATurmaDaAulaDaPresenca() throws Exception {
        // Aluno A1 também frequenta a Turma B e tem presença em uma aula dela
        UUID presencaA1NaTurmaB = UUID.fromString("a7000000-0000-4000-8000-000000000005");
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, TRUE)", TURMA_B_ID, ALUNO_A1_ID);
        registrarPresenca(presencaA1NaTurmaB, AULA_B_ID, ALUNO_A1_ID, false);

        mockMvc.perform(delete("/api/presencas/" + presencaA1NaTurmaB)
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        assertThat(existePresenca(presencaA1NaTurmaB)).isTrue();
    }

    // ---- Autenticação ausente, inválida ou expirada ----

    private List<MockHttpServletRequestBuilder> requisicoesProtegidas() {
        return List.of(
                get(chamada(TURMA_A_ID, DATA_AULA_A)),
                post(chamada(TURMA_A_ID, DATA_NOVA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Sem autenticação", ALUNO_A1_ID, "FALTA")),
                delete("/api/presencas/" + PRESENCA_A1_ID));
    }

    private void verificarQueRetorna401ENadaMudou(String authorization) throws Exception {
        for (MockHttpServletRequestBuilder requisicao : requisicoesProtegidas()) {
            if (authorization != null) {
                requisicao.header(AUTHORIZATION, authorization);
            }
            mockMvc.perform(requisicao).andExpect(status().isUnauthorized());
        }
        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
    }

    @Test
    @DisplayName("Retorna 401 sem token nas três rotas e nada é alterado")
    void retorna401SemToken() throws Exception {
        verificarQueRetorna401ENadaMudou(null);
    }

    @Test
    @DisplayName("Retorna 401 com token malformado nas três rotas e nada é alterado")
    void retorna401ComTokenMalformado() throws Exception {
        verificarQueRetorna401ENadaMudou(bearer(tokenMalformado()));
    }

    @Test
    @DisplayName("Retorna 401 com assinatura inválida nas três rotas e nada é alterado")
    void retorna401ComAssinaturaInvalida() throws Exception {
        verificarQueRetorna401ENadaMudou(bearer(tokenAssinaturaInvalida(PROFESSOR_A_EMAIL, "TEACHER")));
    }

    @Test
    @DisplayName("Retorna 401 com token expirado nas três rotas e nada é alterado")
    void retorna401ComTokenExpirado() throws Exception {
        verificarQueRetorna401ENadaMudou(bearer(tokenExpirado(PROFESSOR_A_EMAIL, "TEACHER")));
    }

    // ---- Administrador ----

    @Test
    @DisplayName("Administrador consulta a chamada de qualquer turma")
    void administradorConsultaChamadaDeQualquerTurma() throws Exception {
        mockMvc.perform(get(chamada(TURMA_A_ID, DATA_AULA_A))
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turmaId").value(TURMA_A_ID.toString()))
                .andExpect(jsonPath("$.listaPresencas.length()").value(2));

        mockMvc.perform(get(chamada(TURMA_B_ID, DATA_AULA_B))
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turmaId").value(TURMA_B_ID.toString()))
                .andExpect(jsonPath("$.descricao").value(DESCRICAO_AULA_B));
    }

    @Test
    @DisplayName("Administrador não registra chamada, conforme a matriz de permissões, e nada é alterado")
    void administradorNaoRegistraChamada() throws Exception {
        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_NOVA))
                        .header(AUTHORIZATION, bearer(tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Tentativa do administrador", ALUNO_A1_ID, "FALTA")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_AULA_A))
                        .header(AUTHORIZATION, bearer(tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Tentativa do administrador", ALUNO_A1_ID, "FALTA")))
                .andExpect(status().isForbidden());

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
        assertThat(descricaoDaAula(AULA_A_ID)).isEqualTo(DESCRICAO_AULA_A);
        assertThat(faltou(PRESENCA_A1_ID)).isFalse();
    }

    @Test
    @DisplayName("Administrador não exclui presença, conforme a matriz de permissões")
    void administradorNaoExcluiPresenca() throws Exception {
        mockMvc.perform(delete("/api/presencas/" + PRESENCA_A1_ID)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isForbidden());

        assertThat(existePresenca(PRESENCA_A1_ID)).isTrue();
        assertThat(totalPresencas()).isEqualTo(4);
    }

    // ---- Cenário inverso e acessos cruzados ----

    static Stream<Arguments> professoresEmTurmaDeOutroProfessor() {
        return Stream.of(
                Arguments.of("Professor A", "A", TURMA_B_ID, DATA_AULA_B, AULA_B_ID, DESCRICAO_AULA_B,
                        PRESENCA_B1_ID, ALUNO_B1_ID),
                Arguments.of("Professor B", "B", TURMA_A_ID, DATA_AULA_A, AULA_A_ID, DESCRICAO_AULA_A,
                        PRESENCA_A1_ID, ALUNO_A1_ID));
    }

    @ParameterizedTest(name = "{0} não consulta, registra nem exclui em turma de outro professor")
    @MethodSource("professoresEmTurmaDeOutroProfessor")
    void professorNaoAcessaTurmaDeOutroProfessor(String professor, String perfil, UUID turmaAlheiaId,
                                                 String dataAulaAlheia, UUID aulaAlheiaId,
                                                 String descricaoAlheia, UUID presencaAlheiaId,
                                                 UUID alunoAlheioId) throws Exception {
        String token = "A".equals(perfil) ? tokenProfessorA() : tokenProfessorB();

        // consulta da chamada
        mockMvc.perform(get(chamada(turmaAlheiaId, dataAulaAlheia))
                        .header(AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        // lançamento em data nova (criaria uma aula)
        mockMvc.perform(post(chamada(turmaAlheiaId, DATA_NOVA))
                        .header(AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Tentativa indevida", alunoAlheioId, "FALTA")))
                .andExpect(status().isForbidden());

        // lançamento em aula existente (alteraria a chamada)
        mockMvc.perform(post(chamada(turmaAlheiaId, dataAulaAlheia))
                        .header(AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoChamada("Tentativa indevida", alunoAlheioId, "FALTA")))
                .andExpect(status().isForbidden());

        // exclusão pelo ID da presença
        mockMvc.perform(delete("/api/presencas/" + presencaAlheiaId)
                        .header(AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
        assertThat(descricaoDaAula(aulaAlheiaId)).isEqualTo(descricaoAlheia);
        assertThat(existePresenca(presencaAlheiaId)).isTrue();
        assertThat(faltou(presencaAlheiaId)).isFalse();
    }

    // ---- Lote misto e rollback transacional ----

    private static String corpoLoteMisto(String descricao) {
        return """
                {"descricao": "%s", "presencas": [
                    {"alunoId": "%s", "status": "FALTA"},
                    {"alunoId": "%s", "status": "FALTA"}]}
                """.formatted(descricao, ALUNO_A1_ID, ALUNO_B1_ID);
    }

    @Test
    @DisplayName("Lote com aluno válido seguido de aluno de outra turma retorna 403 e desfaz aula e presenças")
    void loteMistoDesfazAulaEPresencasQuandoHaAlunoDeOutraTurma() throws Exception {
        // data nova: a aula criada durante o processamento não pode permanecer
        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_NOVA_2))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLoteMisto("Lote misto em data nova")))
                .andExpect(status().isForbidden());

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);

        // aula existente: nem a presença do aluno válido nem a descrição podem ser alteradas
        mockMvc.perform(post(chamada(TURMA_A_ID, DATA_AULA_A))
                        .header(AUTHORIZATION, bearer(tokenProfessorA()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoLoteMisto("Lote misto em aula existente")))
                .andExpect(status().isForbidden());

        assertThat(totalAulas()).isEqualTo(2);
        assertThat(totalPresencas()).isEqualTo(4);
        assertThat(descricaoDaAula(AULA_A_ID)).isEqualTo(DESCRICAO_AULA_A);
        assertThat(faltou(PRESENCA_A1_ID)).isFalse();
        assertThat(faltou(PRESENCA_B1_ID)).isFalse();
    }
}
