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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança das operações de turmas (/api/turmas/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 *
 * Cenário adicional: a Turma A ganha o Aluno A3 com vínculo inativo; existe a
 * Turma C (ativa, sem professor e sem alunos) e o Aluno Livre (sem turma),
 * usados nas operações administrativas.
 */
class TurmaSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final UUID TURMA_C_ID = UUID.fromString("a3000000-0000-4000-8000-000000000003");
    private static final UUID ALUNO_A3_ID = UUID.fromString("a4000000-0000-4000-8000-000000000005");
    private static final UUID ALUNO_LIVRE_ID = UUID.fromString("a4000000-0000-4000-8000-000000000006");

    private static final String CORPO_TURMA =
            "{\"anoCriacao\":2027,\"turno\":\"TARDE\",\"tipo\":\"REGULAR\"}";

    @BeforeEach
    void prepararTurmas() {
        jdbcTemplate.update("INSERT INTO gestao_escolar.turmas "
                + "(id, nome, ano_criacao, turno, tipo, ativa, professor_id) "
                + "VALUES (?, 'Turma C', 2026, 'MANHA', 'REGULAR', TRUE, NULL)", TURMA_C_ID);

        // Aluno A3: vínculo inativo na Turma A
        criarPaciente(ALUNO_A3_ID, "Aluno A3", "000.000.103-03");
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, FALSE)", TURMA_A_ID, ALUNO_A3_ID);

        // Aluno livre: sem nenhuma turma
        criarPaciente(ALUNO_LIVRE_ID, "Aluno Livre", "000.000.301-01");
    }

    private void criarPaciente(UUID id, String nome, String cpf) {
        jdbcTemplate.update("INSERT INTO apae_geral.pacientes "
                + "(id, nome_completo, data_de_nascimento, contato, cpf, is_aluno, is_apagado) "
                + "VALUES (?, ?, DATE '2013-01-01', '(83) 90000-1000', ?, TRUE, FALSE)",
                id, nome, cpf);
    }

    // ---- Auxiliares ----

    private MockHttpServletRequestBuilder requisicao(String metodo, String uri, String corpo) {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(metodo), uri);
        if (corpo != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(corpo);
        }
        return builder;
    }

    private int contar(String sql, Object... args) {
        Integer total = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return total == null ? 0 : total;
    }

    /** Foto de turmas e vínculos, para provar que operações negadas não alteram nada. */
    private String estadoDoBanco() {
        return jdbcTemplate.queryForList("SELECT id, nome, ano_criacao, turno, tipo, ativa, professor_id "
                        + "FROM gestao_escolar.turmas ORDER BY id").toString()
                + jdbcTemplate.queryForList("SELECT turma_id, paciente_id, ativo "
                        + "FROM gestao_escolar.turma_aluno ORDER BY turma_id, paciente_id").toString();
    }

    private static String alunos(UUID turmaId, String sufixo) {
        return "/api/turmas/" + turmaId + "/alunos" + sufixo;
    }

    // ---- Rotas ----

    static Stream<Arguments> operacoesAdministrativas() {
        return Stream.of(
                Stream.of(arguments("POST", "/api/turmas", CORPO_TURMA)),
                operacoesAdministrativasDaTurma(TURMA_A_ID),
                operacoesAdministrativasDaTurma(TURMA_B_ID),
                operacoesAdministrativasDaTurma(TURMA_C_ID))
                .flatMap(operacoes -> operacoes);
    }

    private static Stream<Arguments> operacoesAdministrativasDaTurma(UUID turmaId) {
        return Stream.of(
                arguments("PUT", "/api/turmas/" + turmaId, CORPO_TURMA),
                arguments("DELETE", "/api/turmas/" + turmaId, null),
                arguments("PATCH", "/api/turmas/" + turmaId + "/ativar", null),
                arguments("PATCH", "/api/turmas/" + turmaId + "/desativar", null),
                arguments("PUT", "/api/turmas/" + turmaId + "/professor/" + PROFESSOR_B_ID, null),
                arguments("DELETE", "/api/turmas/" + turmaId + "/professor", null),
                arguments("POST", alunos(turmaId, ""), "[\"" + ALUNO_LIVRE_ID + "\"]"),
                arguments("PATCH", alunos(turmaId, "/" + ALUNO_A1_ID + "/ativar"), null),
                arguments("PATCH", alunos(turmaId, "/" + ALUNO_A1_ID + "/inativar"), null));
    }


    static Stream<Arguments> consultas() {
        return Stream.of(
                arguments("GET", "/api/turmas", null),
                arguments("GET", "/api/turmas/" + TURMA_A_ID, null),
                arguments("GET", alunos(TURMA_A_ID, ""), null),
                arguments("GET", alunos(TURMA_A_ID, "/ativos"), null),
                arguments("GET", alunos(TURMA_A_ID, "/inativos"), null));
    }

    static Stream<Arguments> todasAsRotas() {
        return Stream.concat(operacoesAdministrativas(), consultas());
    }

    static Stream<Arguments> filtrosDaListagem() {
        return Stream.of(
                arguments("", 1),
                arguments("id=" + TURMA_A_ID, 1),
                arguments("id=" + TURMA_B_ID, 0),
                arguments("nome=Turma", 1),
                arguments("anoCriacao=2026", 1),
                arguments("turno=MANHA", 1),
                arguments("tipo=REGULAR", 1),
                arguments("ativa=true", 1),
                arguments("ativa=false", 0));
    }

    // ---- Administrador: operações administrativas ----

    @Test
    @DisplayName("Administrador cria turma")
    void administradorCriaTurma() throws Exception {
        int antes = contar("SELECT count(*) FROM gestao_escolar.turmas");
        mockMvc.perform(requisicao("POST", "/api/turmas", CORPO_TURMA)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isCreated());
        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas")).isEqualTo(antes + 1);
    }

    @Test
    @DisplayName("Administrador atualiza turma")
    void administradorAtualizaTurma() throws Exception {
        mockMvc.perform(requisicao("PUT", "/api/turmas/" + TURMA_A_ID, CORPO_TURMA)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas "
                + "WHERE id = ? AND turno = 'TARDE' AND ano_criacao = 2027", TURMA_A_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador exclui turma")
    void administradorExcluiTurma() throws Exception {
        mockMvc.perform(requisicao("DELETE", "/api/turmas/" + TURMA_C_ID, null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isNoContent());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas WHERE id = ?", TURMA_C_ID)).isZero();
    }

    @Test
    @DisplayName("Administrador desativa turma")
    void administradorDesativaTurma() throws Exception {
        mockMvc.perform(requisicao("PATCH", "/api/turmas/" + TURMA_A_ID + "/desativar", null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas "
                + "WHERE id = ? AND ativa = FALSE", TURMA_A_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador ativa turma")
    void administradorAtivaTurma() throws Exception {
        jdbcTemplate.update("UPDATE gestao_escolar.turmas SET ativa = FALSE WHERE id = ?", TURMA_A_ID);

        mockMvc.perform(requisicao("PATCH", "/api/turmas/" + TURMA_A_ID + "/ativar", null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas "
                + "WHERE id = ? AND ativa = TRUE", TURMA_A_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador atribui professor à turma")
    void administradorAtribuiProfessor() throws Exception {
        mockMvc.perform(requisicao("PUT", "/api/turmas/" + TURMA_C_ID + "/professor/" + PROFESSOR_B_ID, null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas "
                + "WHERE id = ? AND professor_id = ?", TURMA_C_ID, PROFESSOR_B_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador remove professor da turma")
    void administradorRemoveProfessor() throws Exception {
        mockMvc.perform(requisicao("DELETE", "/api/turmas/" + TURMA_A_ID + "/professor", null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turmas "
                + "WHERE id = ? AND professor_id IS NULL", TURMA_A_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador adiciona alunos à turma")
    void administradorAdicionaAlunos() throws Exception {
        mockMvc.perform(requisicao("POST", alunos(TURMA_C_ID, ""), "[\"" + ALUNO_LIVRE_ID + "\"]")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM gestao_escolar.turma_aluno "
                + "WHERE turma_id = ? AND paciente_id = ? AND ativo = TRUE",
                TURMA_C_ID, ALUNO_LIVRE_ID)).isEqualTo(1);
    }

    @Test
    @DisplayName("Administrador inativa e ativa vínculos de alunos")
    void administradorAlteraStatusDosVinculos() throws Exception {
        mockMvc.perform(requisicao("PATCH", alunos(TURMA_A_ID, "/" + ALUNO_A1_ID + "/inativar"), null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());
        assertThat(contar("SELECT count(*) FROM gestao_escolar.turma_aluno "
                + "WHERE turma_id = ? AND paciente_id = ? AND ativo = FALSE",
                TURMA_A_ID, ALUNO_A1_ID)).isEqualTo(1);

        mockMvc.perform(requisicao("PATCH", alunos(TURMA_A_ID, "/" + ALUNO_A3_ID + "/ativar"), null)
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());
        assertThat(contar("SELECT count(*) FROM gestao_escolar.turma_aluno "
                + "WHERE turma_id = ? AND paciente_id = ? AND ativo = TRUE",
                TURMA_A_ID, ALUNO_A3_ID)).isEqualTo(1);
    }

    // ---- Administrador: consultas ----

    @Test
    @DisplayName("Administrador tem acesso institucional às consultas de turmas")
    void administradorConsultaTurmas() throws Exception {
        mockMvc.perform(get("/api/turmas").header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/turmas/" + TURMA_B_ID).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TURMA_B_ID.toString()));

        mockMvc.perform(get(alunos(TURMA_B_ID, "")).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ---- Professor: operações administrativas negadas ----

    @ParameterizedTest(name = "403 para professor em {0} {1}")
    @MethodSource("operacoesAdministrativas")
    void professorNaoExecutaOperacoesAdministrativas(String metodo, String uri, String corpo) throws Exception {
        String antes = estadoDoBanco();

        mockMvc.perform(requisicao(metodo, uri, corpo).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        assertThat(estadoDoBanco()).isEqualTo(antes);
    }

    // ---- Professor: consultas ----

    @Test
    @DisplayName("Professor A consulta a própria turma e as listas de alunos")
    void professorAConsultaPropriaTurmaEListasDeAlunos() throws Exception {
        mockMvc.perform(get("/api/turmas/" + TURMA_A_ID).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TURMA_A_ID.toString()));

        mockMvc.perform(get(alunos(TURMA_A_ID, "")).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get(alunos(TURMA_A_ID, "/ativos")).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(alunos(TURMA_A_ID, "/inativos")).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Professor B consulta a própria turma e as listas de alunos")
    void professorBConsultaPropriaTurmaEListasDeAlunos() throws Exception {
        mockMvc.perform(get("/api/turmas/" + TURMA_B_ID).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(TURMA_B_ID.toString()));

        mockMvc.perform(get(alunos(TURMA_B_ID, "")).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(alunos(TURMA_B_ID, "/ativos")).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(alunos(TURMA_B_ID, "/inativos")).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    static Stream<Arguments> consultasNegadasAoProfessor() {
        return Stream.of(
                arguments("A", "B", TURMA_B_ID),
                arguments("B", "A", TURMA_A_ID),
                arguments("A", "C", TURMA_C_ID),
                arguments("B", "C", TURMA_C_ID));
    }

    private String tokenDoProfessor(String professor) {
        return "A".equals(professor) ? tokenProfessorA() : tokenProfessorB();
    }

    @ParameterizedTest(name = "Professor {0} recebe 403 ao consultar a turma {1}")
    @MethodSource("consultasNegadasAoProfessor")
    void professorNaoConsultaTurmaNaoAutorizada(String professor, String turma, UUID turmaId) throws Exception {
        String token = bearer(tokenDoProfessor(professor));

        mockMvc.perform(get("/api/turmas/" + turmaId).header(AUTHORIZATION, token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(alunos(turmaId, "")).header(AUTHORIZATION, token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(alunos(turmaId, "/ativos")).header(AUTHORIZATION, token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(alunos(turmaId, "/inativos")).header(AUTHORIZATION, token))
                .andExpect(status().isForbidden());
    }

    // ---- Professor: listagem de turmas ----

    @Test
    @DisplayName("Listagem retorna ao professor apenas as turmas autorizadas")
    void listagemRetornaSoTurmasAutorizadas() throws Exception {
        mockMvc.perform(get("/api/turmas").header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(TURMA_A_ID.toString())));

        mockMvc.perform(get("/api/turmas").header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(TURMA_B_ID.toString())));
    }

    @ParameterizedTest(name = "Listagem do professor A com filtro [{0}] retorna {1} turma(s)")
    @MethodSource("filtrosDaListagem")
    void listagemComFiltrosNaoExpoeTurmasNaoAutorizadas(String filtro, int esperado) throws Exception {
        ResultActions resultado = mockMvc.perform(get("/api/turmas?" + filtro)
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(esperado));
        if (esperado == 1) {
            resultado.andExpect(jsonPath("$[0].id").value(TURMA_A_ID.toString()));
        }
    }

    // ---- Autenticação ausente, inválida ou expirada ----

    @ParameterizedTest(name = "401 sem token em {0} {1}")
    @MethodSource("todasAsRotas")
    void retorna401SemToken(String metodo, String uri, String corpo) throws Exception {
        String antes = estadoDoBanco();

        mockMvc.perform(requisicao(metodo, uri, corpo)).andExpect(status().isUnauthorized());

        assertThat(estadoDoBanco()).isEqualTo(antes);
    }

    @ParameterizedTest(name = "401 com token malformado em {0} {1}")
    @MethodSource("todasAsRotas")
    void retorna401ComTokenMalformado(String metodo, String uri, String corpo) throws Exception {
        mockMvc.perform(requisicao(metodo, uri, corpo).header(AUTHORIZATION, bearer(tokenMalformado())))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "401 com assinatura inválida em {0} {1}")
    @MethodSource("todasAsRotas")
    void retorna401ComAssinaturaInvalida(String metodo, String uri, String corpo) throws Exception {
        mockMvc.perform(requisicao(metodo, uri, corpo).header(AUTHORIZATION,
                        bearer(tokenAssinaturaInvalida(ADMIN_EMAIL, "ADMIN"))))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "401 com token expirado em {0} {1}")
    @MethodSource("todasAsRotas")
    void retorna401ComTokenExpirado(String metodo, String uri, String corpo) throws Exception {
        mockMvc.perform(requisicao(metodo, uri, corpo).header(AUTHORIZATION,
                        bearer(tokenExpirado(ADMIN_EMAIL, "ADMIN"))))
                .andExpect(status().isUnauthorized());
    }
}
