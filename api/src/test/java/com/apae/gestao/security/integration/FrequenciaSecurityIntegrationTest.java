package com.apae.gestao.security.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.sql.Date;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança das consultas de frequência (/api/frequencia/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 *
 * Cenário adicional: o Aluno A1 também é matriculado na Turma B, com presenças
 * em aulas das duas turmas, para validar o recorte do histórico por professor.
 */
class FrequenciaSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final UUID AULA_A1_ID = UUID.fromString("a5000000-0000-4000-8000-000000000001");
    private static final UUID AULA_A2_ID = UUID.fromString("a5000000-0000-4000-8000-000000000002");
    private static final UUID AULA_B1_ID = UUID.fromString("a5000000-0000-4000-8000-000000000003");

    @BeforeEach
    void prepararFrequencia() {
        // Aluno A1 também está na Turma B
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, TRUE)", TURMA_B_ID, ALUNO_A1_ID);

        criarAula(AULA_A1_ID, TURMA_A_ID, "2026-03-02", "Aula A1");
        criarAula(AULA_A2_ID, TURMA_A_ID, "2026-03-09", "Aula A2");
        criarAula(AULA_B1_ID, TURMA_B_ID, "2026-03-03", "Aula B1");

        registrarPresenca(AULA_A1_ID, ALUNO_A1_ID, false);
        registrarPresenca(AULA_A2_ID, ALUNO_A1_ID, true);
        registrarPresenca(AULA_B1_ID, ALUNO_A1_ID, false);
        registrarPresenca(AULA_A1_ID, ALUNO_A2_ID, false);
        registrarPresenca(AULA_B1_ID, ALUNO_B1_ID, false);
        registrarPresenca(AULA_B1_ID, ALUNO_B2_ID, true);
    }

    private void criarAula(UUID aulaId, UUID turmaId, String data, String descricao) {
        jdbcTemplate.update("INSERT INTO gestao_escolar.aulas (id, turma_id, data, descricao) "
                + "VALUES (?, ?, ?, ?)", aulaId, turmaId, Date.valueOf(data), descricao);
    }

    private void registrarPresenca(UUID aulaId, UUID alunoId, boolean faltou) {
        jdbcTemplate.update("INSERT INTO gestao_escolar.presencas (aula_id, paciente_id, faltou) "
                + "VALUES (?, ?, ?)", aulaId, alunoId, faltou);
    }

    private static String resumoTurma(UUID turmaId) {
        return "/api/frequencia/turma/" + turmaId + "/resumo";
    }

    private static String alunosTurma(UUID turmaId) {
        return "/api/frequencia/turma/" + turmaId + "/alunos";
    }

    private static String historicoAluno(UUID alunoId) {
        return "/api/frequencia/aluno/" + alunoId + "/historico";
    }

    static Stream<String> rotasFrequencia() {
        return Stream.of(
                resumoTurma(TURMA_A_ID),
                alunosTurma(TURMA_A_ID),
                historicoAluno(ALUNO_A1_ID));
    }

    // ---- Professor com vínculo ----

    @Test
    @DisplayName("Professor consulta o resumo de frequência da própria turma")
    void professorConsultaResumoDaPropriaTurma() throws Exception {
        mockMvc.perform(get(resumoTurma(TURMA_A_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Professor lista a frequência apenas dos alunos das suas turmas")
    void professorListaAlunosDaPropriaTurma() throws Exception {
        mockMvc.perform(get(alunosTurma(TURMA_A_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].id",
                        containsInAnyOrder(ALUNO_A1_ID.toString(), ALUNO_A2_ID.toString())));
    }

    // ---- Professor sem vínculo ----

    @Test
    @DisplayName("Professor não consulta o resumo de turma não autorizada")
    void professorNaoConsultaResumoDeTurmaNaoAutorizada() throws Exception {
        mockMvc.perform(get(resumoTurma(TURMA_B_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Professor não lista alunos de turma não autorizada")
    void professorNaoListaAlunosDeTurmaNaoAutorizada() throws Exception {
        mockMvc.perform(get(alunosTurma(TURMA_B_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Professor não consulta o histórico de aluno sem vínculo autorizado")
    void professorNaoConsultaHistoricoDeAlunoSemVinculo() throws Exception {
        mockMvc.perform(get(historicoAluno(ALUNO_B2_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());
    }

    // ---- Aluno com presenças em mais de uma turma ----

    @Test
    @DisplayName("Histórico do aluno em duas turmas retorna ao professor A só os registros da turma A")
    void historicoDoAlunoEmDuasTurmasRetornaSoRegistrosDoProfessorA() throws Exception {
        mockMvc.perform(get(historicoAluno(ALUNO_A1_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].descricaoAula",
                        containsInAnyOrder("Aula A1", "Aula A2")));
    }

    @Test
    @DisplayName("Histórico do aluno em duas turmas retorna ao professor B só os registros da turma B")
    void historicoDoAlunoEmDuasTurmasRetornaSoRegistrosDoProfessorB() throws Exception {
        mockMvc.perform(get(historicoAluno(ALUNO_A1_ID)).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[*].descricaoAula", containsInAnyOrder("Aula B1")));
    }

    // ---- Paginação ----

    @Test
    @DisplayName("Totais de paginação do histórico não incluem registros fora do acesso do professor")
    void paginacaoDoHistoricoNaoExpoeRegistrosForaDoAcesso() throws Exception {
        mockMvc.perform(get(historicoAluno(ALUNO_A1_ID))
                        .param("page", "0").param("size", "1")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        // página além do permitido não revela o registro da turma B
        mockMvc.perform(get(historicoAluno(ALUNO_A1_ID))
                        .param("page", "2").param("size", "1")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    @DisplayName("Totais de paginação da lista de alunos não incluem alunos de outras turmas")
    void paginacaoDaListaDeAlunosNaoExpoeAlunosDeOutraTurma() throws Exception {
        mockMvc.perform(get(alunosTurma(TURMA_A_ID))
                        .param("page", "0").param("size", "1")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    // ---- Administrador ----

    @Test
    @DisplayName("Administrador tem acesso institucional às consultas de frequência")
    void administradorConsultaFrequenciaInstitucional() throws Exception {
        mockMvc.perform(get(resumoTurma(TURMA_B_ID)).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        mockMvc.perform(get(alunosTurma(TURMA_B_ID)).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(3));

        mockMvc.perform(get(historicoAluno(ALUNO_A1_ID)).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    // ---- Autenticação ausente, inválida ou expirada ----

    @ParameterizedTest(name = "401 sem token em {0}")
    @MethodSource("rotasFrequencia")
    void retorna401SemToken(String rota) throws Exception {
        mockMvc.perform(get(rota)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "401 com token malformado em {0}")
    @MethodSource("rotasFrequencia")
    void retorna401ComTokenMalformado(String rota) throws Exception {
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(tokenMalformado())))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "401 com assinatura inválida em {0}")
    @MethodSource("rotasFrequencia")
    void retorna401ComAssinaturaInvalida(String rota) throws Exception {
        mockMvc.perform(get(rota).header(AUTHORIZATION,
                        bearer(tokenAssinaturaInvalida(PROFESSOR_A_EMAIL, "TEACHER"))))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "401 com token expirado em {0}")
    @MethodSource("rotasFrequencia")
    void retorna401ComTokenExpirado(String rota) throws Exception {
        mockMvc.perform(get(rota).header(AUTHORIZATION,
                        bearer(tokenExpirado(PROFESSOR_A_EMAIL, "TEACHER"))))
                .andExpect(status().isUnauthorized());
    }
}
