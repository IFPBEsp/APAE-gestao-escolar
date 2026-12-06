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

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança e autoria das avaliações (/api/avaliacoes/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 *
 * Cenário adicional: uma avaliação do Professor A para o Aluno A1 e uma do
 * Professor B para o Aluno B1.
 */
class AvaliacaoSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final String BASE = "/api/avaliacoes";

    private static final UUID AVALIACAO_A1_ID = UUID.fromString("a6000000-0000-4000-8000-000000000001");
    private static final UUID AVALIACAO_B1_ID = UUID.fromString("a6000000-0000-4000-8000-000000000002");

    private static final String DESCRICAO_A1 = "Avaliação original do professor A";
    private static final String DESCRICAO_B1 = "Avaliação original do professor B";

    private static final String DATA_PADRAO = "2026-03-02 10:00:00";

    @BeforeEach
    void prepararAvaliacoes() {
        inserirAvaliacao(AVALIACAO_A1_ID, DESCRICAO_A1, ALUNO_A1_ID, PROFESSOR_A_ID);
        inserirAvaliacao(AVALIACAO_B1_ID, DESCRICAO_B1, ALUNO_B1_ID, PROFESSOR_B_ID);
    }

    // ---- Apoio ----

    private void inserirAvaliacao(UUID id, String descricao, UUID alunoId, UUID professorId) {
        inserirAvaliacao(id, descricao, alunoId, professorId, DATA_PADRAO);
    }

    private void inserirAvaliacao(UUID id, String descricao, UUID alunoId, UUID professorId, String dataHora) {
        jdbcTemplate.update("INSERT INTO gestao_escolar.avaliacoes "
                        + "(id, descricao, data_avaliacao, paciente_id, professor_id) VALUES (?, ?, ?, ?, ?)",
                id, descricao, Timestamp.valueOf(dataHora), alunoId, professorId);
    }

    private void vincularAlunoA1AoProfessorB() {
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, TRUE)", TURMA_B_ID, ALUNO_A1_ID);
    }

    private int totalAvaliacoes() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gestao_escolar.avaliacoes", Integer.class);
    }

    private int totalAvaliacoesDoProfessor(UUID professorId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gestao_escolar.avaliacoes WHERE professor_id = ?", Integer.class, professorId);
    }

    private String descricaoNoBanco(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT descricao FROM gestao_escolar.avaliacoes WHERE id = ?", String.class, id);
    }

    private UUID alunoNoBanco(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT paciente_id FROM gestao_escolar.avaliacoes WHERE id = ?", UUID.class, id);
    }

    private UUID professorNoBanco(UUID id) {
        return jdbcTemplate.queryForObject(
                "SELECT professor_id FROM gestao_escolar.avaliacoes WHERE id = ?", UUID.class, id);
    }

    /** Retrato completo da tabela (quantidade e conteúdo), para comparar antes e depois de uma requisição negada. */
    private List<Map<String, Object>> estadoDasAvaliacoes() {
        return jdbcTemplate.queryForList("SELECT id, descricao, data_avaliacao, paciente_id, professor_id "
                + "FROM gestao_escolar.avaliacoes ORDER BY id");
    }

    private static String corpo(String descricao, UUID alunoId, UUID professorId) {
        String professor = professorId == null ? "" : ",\"professorId\":\"" + professorId + "\"";
        return "{\"descricao\":\"" + descricao + "\",\"alunoId\":\"" + alunoId + "\"" + professor + "}";
    }

    private ResultActions consultar(String token, String rota) throws Exception {
        return mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token)));
    }

    private ResultActions criar(String token, String corpo) throws Exception {
        return mockMvc.perform(post(BASE).header(AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions atualizar(String token, UUID id, String corpo) throws Exception {
        return mockMvc.perform(put(BASE + "/" + id).header(AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions excluir(String token, UUID id) throws Exception {
        return mockMvc.perform(delete(BASE + "/" + id).header(AUTHORIZATION, bearer(token)));
    }

    private static MockHttpServletRequestBuilder requisicao(HttpMethod metodo, String rota) {
        return request(metodo, rota)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo("Texto qualquer", ALUNO_A1_ID, null));
    }

    private void esperar401SemAlterarBanco(MockHttpServletRequestBuilder requisicao) throws Exception {
        List<Map<String, Object>> antes = estadoDasAvaliacoes();

        mockMvc.perform(requisicao).andExpect(status().isUnauthorized());

        assertEquals(antes, estadoDasAvaliacoes(),
                "Requisição não autenticada não pode alterar as avaliações no banco");
    }

    static Stream<Arguments> rotasAvaliacao() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, BASE),
                Arguments.of(HttpMethod.GET, BASE + "/" + AVALIACAO_A1_ID),
                Arguments.of(HttpMethod.GET, BASE + "/alunos/" + ALUNO_A1_ID),
                Arguments.of(HttpMethod.GET, BASE + "/professores/" + PROFESSOR_A_ID),
                Arguments.of(HttpMethod.POST, BASE),
                Arguments.of(HttpMethod.PUT, BASE + "/" + AVALIACAO_A1_ID),
                Arguments.of(HttpMethod.DELETE, BASE + "/" + AVALIACAO_A1_ID));
    }

    // ---- Criação e autoria ----

    @Test
    @DisplayName("Professor cria avaliação para aluno autorizado e a autoria é do professor autenticado")
    void professorCriaAvaliacaoParaAlunoAutorizado() throws Exception {
        criar(tokenProfessorA(), corpo("Nova avaliação", ALUNO_A2_ID, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alunoId").value(ALUNO_A2_ID.toString()))
                .andExpect(jsonPath("$.professorId").value(PROFESSOR_A_ID.toString()));

        assertEquals(2, totalAvaliacoesDoProfessor(PROFESSOR_A_ID));
    }

    @Test
    @DisplayName("Informar professorId de outro professor na criação não falsifica a autoria")
    void professorIdDeOutroProfessorNaoFalsificaAutoriaNaCriacao() throws Exception {
        criar(tokenProfessorA(), corpo("Tentativa de falsificar autoria", ALUNO_A2_ID, PROFESSOR_B_ID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.professorId").value(PROFESSOR_A_ID.toString()));

        assertEquals(2, totalAvaliacoesDoProfessor(PROFESSOR_A_ID));
        assertEquals(1, totalAvaliacoesDoProfessor(PROFESSOR_B_ID));
    }

    @Test
    @DisplayName("Professor não cria avaliação para aluno fora do seu acesso")
    void professorNaoCriaAvaliacaoParaAlunoForaDoAcesso() throws Exception {
        criar(tokenProfessorA(), corpo("Aluno de outra turma", ALUNO_B2_ID, null))
                .andExpect(status().isForbidden());

        assertEquals(2, totalAvaliacoes());
    }

    // ---- Atualização ----

    @Test
    @DisplayName("Professor edita a própria avaliação")
    void professorEditaPropriaAvaliacao() throws Exception {
        atualizar(tokenProfessorA(), AVALIACAO_A1_ID, corpo("Descrição atualizada", ALUNO_A1_ID, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.professorId").value(PROFESSOR_A_ID.toString()));

        assertEquals("Descrição atualizada", descricaoNoBanco(AVALIACAO_A1_ID));
    }

    @Test
    @DisplayName("Professor não edita avaliação de outro professor")
    void professorNaoEditaAvaliacaoDeOutroProfessor() throws Exception {
        atualizar(tokenProfessorA(), AVALIACAO_B1_ID, corpo("Edição indevida", ALUNO_B1_ID, null))
                .andExpect(status().isForbidden());

        assertEquals(DESCRICAO_B1, descricaoNoBanco(AVALIACAO_B1_ID));
        assertEquals(PROFESSOR_B_ID, professorNoBanco(AVALIACAO_B1_ID));
    }

    @Test
    @DisplayName("Professor com vínculo ao mesmo aluno não edita avaliação de outro professor")
    void professorComVinculoAoAlunoNaoEditaAvaliacaoAlheia() throws Exception {
        vincularAlunoA1AoProfessorB();

        atualizar(tokenProfessorB(), AVALIACAO_A1_ID, corpo("Edição indevida", ALUNO_A1_ID, null))
                .andExpect(status().isForbidden());

        assertEquals(DESCRICAO_A1, descricaoNoBanco(AVALIACAO_A1_ID));
        assertEquals(PROFESSOR_A_ID, professorNoBanco(AVALIACAO_A1_ID));
    }

    @Test
    @DisplayName("Atualização não permite trocar o aluno para um fora do acesso do professor")
    void atualizacaoNaoPermiteTrocarAlunoParaForaDoAcesso() throws Exception {
        atualizar(tokenProfessorA(), AVALIACAO_A1_ID, corpo("Mudando de aluno", ALUNO_B1_ID, null))
                .andExpect(status().isForbidden());

        assertEquals(ALUNO_A1_ID, alunoNoBanco(AVALIACAO_A1_ID));
        assertEquals(DESCRICAO_A1, descricaoNoBanco(AVALIACAO_A1_ID));
    }

    @Test
    @DisplayName("Atualização não permite transferir a autoria informando outro professorId")
    void atualizacaoNaoTransfereAutoriaPorProfessorId() throws Exception {
        atualizar(tokenProfessorA(), AVALIACAO_A1_ID, corpo("Tentando transferir", ALUNO_A1_ID, PROFESSOR_B_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.professorId").value(PROFESSOR_A_ID.toString()));

        assertEquals(PROFESSOR_A_ID, professorNoBanco(AVALIACAO_A1_ID));
    }

    // ---- Exclusão ----

    @Test
    @DisplayName("Professor exclui a própria avaliação")
    void professorExcluiPropriaAvaliacao() throws Exception {
        excluir(tokenProfessorA(), AVALIACAO_A1_ID).andExpect(status().isNoContent());

        assertEquals(1, totalAvaliacoes());
        assertEquals(0, totalAvaliacoesDoProfessor(PROFESSOR_A_ID));
    }

    @Test
    @DisplayName("Professor não exclui avaliação de outro professor")
    void professorNaoExcluiAvaliacaoDeOutroProfessor() throws Exception {
        excluir(tokenProfessorA(), AVALIACAO_B1_ID).andExpect(status().isForbidden());

        assertEquals(2, totalAvaliacoes());
    }

    @Test
    @DisplayName("Professor com vínculo ao mesmo aluno não exclui avaliação de outro professor")
    void professorComVinculoAoAlunoNaoExcluiAvaliacaoAlheia() throws Exception {
        vincularAlunoA1AoProfessorB();

        excluir(tokenProfessorB(), AVALIACAO_A1_ID).andExpect(status().isForbidden());

        assertEquals(2, totalAvaliacoes());
    }

    // ---- Consultas ----

    @Test
    @DisplayName("Listagem geral retorna ao professor apenas avaliações do seu acesso")
    void listagemGeralRetornaSomenteRegistrosPermitidos() throws Exception {
        consultar(tokenProfessorA(), BASE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(AVALIACAO_A1_ID.toString())));
    }

    @Test
    @DisplayName("Professor consulta por ID a própria avaliação e não a de outro professor")
    void consultaPorIdRespeitaAcessoDoProfessor() throws Exception {
        consultar(tokenProfessorA(), BASE + "/" + AVALIACAO_A1_ID).andExpect(status().isOk());
        consultar(tokenProfessorA(), BASE + "/" + AVALIACAO_B1_ID).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Consulta por aluno retorna avaliações do aluno vinculado e lista vazia para aluno sem vínculo")
    void consultaPorAlunoRespeitaVinculoDoProfessor() throws Exception {
        consultar(tokenProfessorA(), BASE + "/alunos/" + ALUNO_A1_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(AVALIACAO_A1_ID.toString())));

        consultar(tokenProfessorA(), BASE + "/alunos/" + ALUNO_B1_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Consulta por professor só é permitida para o próprio professor")
    void consultaPorProfessorSoParaOProprioProfessor() throws Exception {
        consultar(tokenProfessorA(), BASE + "/professores/" + PROFESSOR_A_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(AVALIACAO_A1_ID.toString())));

        consultar(tokenProfessorA(), BASE + "/professores/" + PROFESSOR_B_ID)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Professor ativo enxerga avaliação anterior de outro professor para aluno vinculado, e o outro professor vê só a sua")
    void historicoComMultiplosAutoresRespeitaVinculo() throws Exception {
        UUID avaliacaoAnteriorId = UUID.fromString("a6000000-0000-4000-8000-000000000003");
        inserirAvaliacao(avaliacaoAnteriorId, "Avaliação anterior escrita pelo professor B",
                ALUNO_A1_ID, PROFESSOR_B_ID, "2026-02-16 09:00:00");

        // Professor A (vinculado ao aluno A1) vê o histórico completo do aluno, com os dois autores
        consultar(tokenProfessorA(), BASE + "/alunos/" + ALUNO_A1_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].id",
                        containsInAnyOrder(AVALIACAO_A1_ID.toString(), avaliacaoAnteriorId.toString())));

        // A listagem geral inclui a avaliação anterior, mas continua sem a do aluno B1
        consultar(tokenProfessorA(), BASE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].id",
                        containsInAnyOrder(AVALIACAO_A1_ID.toString(), avaliacaoAnteriorId.toString())));

        // A consulta por ID da avaliação anterior também é permitida ao professor vinculado
        consultar(tokenProfessorA(), BASE + "/" + avaliacaoAnteriorId).andExpect(status().isOk());

        // Professor B não tem vínculo com o aluno A1: vê apenas a avaliação que ele mesmo escreveu
        consultar(tokenProfessorB(), BASE + "/alunos/" + ALUNO_A1_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(avaliacaoAnteriorId.toString())));
    }

    // ---- Administrador ----

    @Test
    @DisplayName("Administrador tem acesso institucional às consultas de avaliações")
    void administradorConsultaAvaliacoesInstitucionalmente() throws Exception {
        consultar(tokenAdmin(), BASE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id",
                        containsInAnyOrder(AVALIACAO_A1_ID.toString(), AVALIACAO_B1_ID.toString())));

        consultar(tokenAdmin(), BASE + "/" + AVALIACAO_B1_ID).andExpect(status().isOk());

        consultar(tokenAdmin(), BASE + "/alunos/" + ALUNO_B1_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(AVALIACAO_B1_ID.toString())));

        consultar(tokenAdmin(), BASE + "/professores/" + PROFESSOR_B_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(AVALIACAO_B1_ID.toString())));
    }

    @Test
    @DisplayName("Administrador não cria avaliação (somente professor escreve avaliações)")
    void administradorNaoCriaAvaliacao() throws Exception {
        List<Map<String, Object>> antes = estadoDasAvaliacoes();

        criar(tokenAdmin(), corpo("Criação indevida pelo administrador", ALUNO_A1_ID, null))
                .andExpect(status().isForbidden());

        assertEquals(antes, estadoDasAvaliacoes());
    }

    @Test
    @DisplayName("Administrador não atualiza avaliação de professor")
    void administradorNaoAtualizaAvaliacao() throws Exception {
        List<Map<String, Object>> antes = estadoDasAvaliacoes();

        atualizar(tokenAdmin(), AVALIACAO_A1_ID, corpo("Edição indevida pelo administrador", ALUNO_A1_ID, null))
                .andExpect(status().isForbidden());

        assertEquals(antes, estadoDasAvaliacoes());
    }

    @Test
    @DisplayName("Administrador não exclui avaliação de professor")
    void administradorNaoExcluiAvaliacao() throws Exception {
        List<Map<String, Object>> antes = estadoDasAvaliacoes();

        excluir(tokenAdmin(), AVALIACAO_B1_ID).andExpect(status().isForbidden());

        assertEquals(antes, estadoDasAvaliacoes());
    }

    // ---- Autenticação ausente, inválida ou expirada ----

    @ParameterizedTest(name = "401 sem token em {0} {1}")
    @MethodSource("rotasAvaliacao")
    void retorna401SemToken(HttpMethod metodo, String rota) throws Exception {
        esperar401SemAlterarBanco(requisicao(metodo, rota));
    }

    @ParameterizedTest(name = "401 com token malformado em {0} {1}")
    @MethodSource("rotasAvaliacao")
    void retorna401ComTokenMalformado(HttpMethod metodo, String rota) throws Exception {
        esperar401SemAlterarBanco(requisicao(metodo, rota).header(AUTHORIZATION, bearer(tokenMalformado())));
    }

    @ParameterizedTest(name = "401 com assinatura inválida em {0} {1}")
    @MethodSource("rotasAvaliacao")
    void retorna401ComAssinaturaInvalida(HttpMethod metodo, String rota) throws Exception {
        esperar401SemAlterarBanco(requisicao(metodo, rota).header(AUTHORIZATION,
                bearer(tokenAssinaturaInvalida(PROFESSOR_A_EMAIL, "TEACHER"))));
    }

    @ParameterizedTest(name = "401 com token expirado em {0} {1}")
    @MethodSource("rotasAvaliacao")
    void retorna401ComTokenExpirado(HttpMethod metodo, String rota) throws Exception {
        esperar401SemAlterarBanco(requisicao(metodo, rota).header(AUTHORIZATION,
                bearer(tokenExpirado(PROFESSOR_A_EMAIL, "TEACHER"))));
    }
}
