package com.apae.gestao.security.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.List;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de segurança das consultas e vínculos de alunos (/api/alunos/**).
 * Reutiliza a infraestrutura compartilhada de AbstractSecurityIntegrationTest.
 *
 * Cenário base: Aluno A1 e A2 na Turma A (Professor A); Aluno B1 e B2 na Turma B (Professor B).
 */
class AlunoSecurityIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final String ALUNOS = "/api/alunos";

    private static String aluno(UUID alunoId) {
        return ALUNOS + "/" + alunoId;
    }

    // ---- Administrador ----

    @Test
    @DisplayName("Administrador consulta aluno de qualquer turma")
    void administradorConsultaAlunoDeQualquerTurma() throws Exception {
        mockMvc.perform(get(aluno(ALUNO_A1_ID)).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_A1_ID.toString()))
                .andExpect(jsonPath("$.nome").value("Aluno A1"))
                .andExpect(jsonPath("$.nomeTurmaAtual").value("Turma A"));

        mockMvc.perform(get(aluno(ALUNO_B1_ID)).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeTurmaAtual").value("Turma B"));
    }

    @Test
    @DisplayName("Administrador lista todos os alunos com os totais de paginação completos")
    void administradorListaTodosOsAlunos() throws Exception {
        mockMvc.perform(get(ALUNOS).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(4))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(
                        ALUNO_A1_ID.toString(), ALUNO_A2_ID.toString(),
                        ALUNO_B1_ID.toString(), ALUNO_B2_ID.toString())))
                .andExpect(content().string(containsString("\"totalElements\":4")));
    }

    @Test
    @DisplayName("Administrador filtra por nome e pagina a listagem de alunos")
    void administradorFiltraEPaginaAListagem() throws Exception {
        mockMvc.perform(get(ALUNOS).param("nome", "Aluno A1")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].nome").value("Aluno A1"))
                .andExpect(content().string(containsString("\"totalElements\":1")));

        mockMvc.perform(get(ALUNOS).param("page", "0").param("size", "2")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(content().string(containsString("\"totalElements\":4")))
                .andExpect(content().string(containsString("\"totalPages\":2")));
    }

    @Test
    @DisplayName("Administrador lista apenas alunos com vínculo ativo quando solicitado")
    void administradorListaApenasAlunosAtivos() throws Exception {
        jdbcTemplate.update("UPDATE gestao_escolar.turma_aluno SET ativo = FALSE "
                + "WHERE turma_id = ? AND paciente_id = ?", TURMA_A_ID, ALUNO_A2_ID);

        mockMvc.perform(get(ALUNOS).param("apenasAtivos", "true")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(content().string(containsString("\"totalElements\":3")));

        mockMvc.perform(get(ALUNOS).param("apenasAtivos", "false")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"totalElements\":4")));
    }

    // ---- Professor ----

    @Test
    @DisplayName("Professor não lista alunos, com ou sem filtro e paginação")
    void professorNaoListaAlunos() throws Exception {
        mockMvc.perform(get(ALUNOS).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(ALUNOS).param("nome", "Aluno B1")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(ALUNOS).param("apenasAtivos", "true").param("page", "0").param("size", "1")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Professor consulta os alunos da própria turma")
    void professorConsultaAlunosDaPropriaTurma() throws Exception {
        mockMvc.perform(get(aluno(ALUNO_A1_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_A1_ID.toString()))
                .andExpect(jsonPath("$.nomeTurmaAtual").value("Turma A"));

        mockMvc.perform(get(aluno(ALUNO_A2_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_A2_ID.toString()));

        // cenário inverso: o Professor B consulta os alunos da Turma B
        mockMvc.perform(get(aluno(ALUNO_B1_ID)).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_B1_ID.toString()))
                .andExpect(jsonPath("$.nomeTurmaAtual").value("Turma B"));

        mockMvc.perform(get(aluno(ALUNO_B2_ID)).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_B2_ID.toString()));
    }

    @Test
    @DisplayName("Professor não consulta aluno de outra turma informando o ID diretamente")
    void professorNaoConsultaAlunoDeOutraTurma() throws Exception {
        mockMvc.perform(get(aluno(ALUNO_B1_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(aluno(ALUNO_B2_ID)).header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(aluno(ALUNO_A1_ID)).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(aluno(ALUNO_A2_ID)).header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isForbidden());
    }

    // ---- Atualização da turma do aluno ----

    private static String corpoTurma(UUID turmaId) {
        return "{\"novaTurmaId\": \"%s\"}".formatted(turmaId);
    }

    private int vinculos(UUID turmaId, UUID alunoId, boolean ativo) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gestao_escolar.turma_aluno "
                        + "WHERE turma_id = ? AND paciente_id = ? AND ativo = ?",
                Integer.class, turmaId, alunoId, ativo);
    }

    private int totalVinculos() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gestao_escolar.turma_aluno", Integer.class);
    }

    private int totalVinculosAtivos() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gestao_escolar.turma_aluno WHERE ativo = TRUE", Integer.class);
    }

    /** Fotografia da tabela turma_aluno, para comparar o estado antes e depois de uma operação. */
    private List<String> snapshotVinculos() {
        return jdbcTemplate.queryForList(
                "SELECT CONCAT(turma_id, ':', paciente_id, ':', ativo) "
                        + "FROM gestao_escolar.turma_aluno ORDER BY 1", String.class);
    }

    private void verificarTransferenciaNegada(String token, UUID alunoId, UUID novaTurmaId) throws Exception {
        List<String> antes = snapshotVinculos();

        mockMvc.perform(patch(aluno(alunoId) + "/turma")
                        .header(AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoTurma(novaTurmaId)))
                .andExpect(status().isForbidden());

        assertThat(snapshotVinculos()).isEqualTo(antes);
    }

    @Test
    @DisplayName("Administrador atualiza a turma do aluno: vínculo anterior é desativado, o novo é ativado e o total de ativos não muda")
    void administradorAtualizaATurmaDoAluno() throws Exception {
        int totalAntes = totalVinculos();
        int ativosAntes = totalVinculosAtivos();

        mockMvc.perform(patch(aluno(ALUNO_A1_ID) + "/turma")
                        .header(AUTHORIZATION, bearer(tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoTurma(TURMA_B_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_A1_ID.toString()))
                .andExpect(jsonPath("$.nomeTurmaAtual").value("Turma B"));

        assertThat(vinculos(TURMA_A_ID, ALUNO_A1_ID, true)).isZero();
        assertThat(vinculos(TURMA_A_ID, ALUNO_A1_ID, false)).isEqualTo(1);
        assertThat(vinculos(TURMA_B_ID, ALUNO_A1_ID, true)).isEqualTo(1);
        assertThat(totalVinculosAtivos()).isEqualTo(ativosAntes);
        assertThat(totalVinculos()).isEqualTo(totalAntes + 1);
    }

    @Test
    @DisplayName("Administrador vincula a uma turma um aluno sem vínculo ativo prévio")
    void administradorVinculaAlunoSemTurmaAtual() throws Exception {
        jdbcTemplate.update("UPDATE gestao_escolar.turma_aluno SET ativo = FALSE "
                + "WHERE turma_id = ? AND paciente_id = ?", TURMA_A_ID, ALUNO_A2_ID);
        int ativosAntes = totalVinculosAtivos();

        mockMvc.perform(patch(aluno(ALUNO_A2_ID) + "/turma")
                        .header(AUTHORIZATION, bearer(tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoTurma(TURMA_B_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ALUNO_A2_ID.toString()))
                .andExpect(jsonPath("$.nomeTurmaAtual").value("Turma B"));

        assertThat(vinculos(TURMA_A_ID, ALUNO_A2_ID, true)).isZero();
        assertThat(vinculos(TURMA_B_ID, ALUNO_A2_ID, true)).isEqualTo(1);
        assertThat(totalVinculosAtivos()).isEqualTo(ativosAntes + 1);
    }

    @Test
    @DisplayName("Professor não atualiza a turma do aluno e os vínculos permanecem intactos")
    void professorNaoAtualizaATurmaDoAluno() throws Exception {
        // professor com vínculo tentando transferir o próprio aluno
        verificarTransferenciaNegada(tokenProfessorA(), ALUNO_A1_ID, TURMA_B_ID);
        // professor tentando trazer para a sua turma um aluno de outra turma
        verificarTransferenciaNegada(tokenProfessorB(), ALUNO_A1_ID, TURMA_B_ID);
        // professor tentando levar para a sua turma um aluno que não é dele
        verificarTransferenciaNegada(tokenProfessorA(), ALUNO_B1_ID, TURMA_A_ID);
    }

    // ---- Histórico de avaliações ----

    private static final String AVALIACAO_PROFESSOR_A = "Avaliacao do Professor A";
    private static final String AVALIACAO_PROFESSOR_B = "Avaliacao do Professor B";
    private static final String AVALIACAO_ALUNO_B1 = "Avaliacao do aluno B1";

    private void registrarAvaliacao(String token, UUID alunoId, String descricao) throws Exception {
        mockMvc.perform(post("/api/avaliacoes")
                        .header(AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alunoId\": \"%s\", \"descricao\": \"%s\"}".formatted(alunoId, descricao)))
                .andExpect(status().is2xxSuccessful());
    }

    /**
     * O Aluno A1 também esteve na Turma B (vínculo anterior, hoje inativo) e foi avaliado
     * pelos dois professores. O Professor B também avaliou o Aluno B1.
     */
    private void prepararAvaliacoesDeAlunoComVinculoAnterior() throws Exception {
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, TRUE)", TURMA_B_ID, ALUNO_A1_ID);
        registrarAvaliacao(tokenProfessorA(), ALUNO_A1_ID, AVALIACAO_PROFESSOR_A);
        registrarAvaliacao(tokenProfessorB(), ALUNO_A1_ID, AVALIACAO_PROFESSOR_B);
        jdbcTemplate.update("UPDATE gestao_escolar.turma_aluno SET ativo = FALSE "
                + "WHERE turma_id = ? AND paciente_id = ?", TURMA_B_ID, ALUNO_A1_ID);
        registrarAvaliacao(tokenProfessorB(), ALUNO_B1_ID, AVALIACAO_ALUNO_B1);
    }

    @Test
    @DisplayName("Professor com vínculo ativo vê todas as avaliações do aluno")
    void professorComVinculoAtivoVeTodasAsAvaliacoes() throws Exception {
        prepararAvaliacoesDeAlunoComVinculoAnterior();

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/avaliacoes")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].descricao",
                        containsInAnyOrder(AVALIACAO_PROFESSOR_A, AVALIACAO_PROFESSOR_B)));
    }

    @Test
    @DisplayName("Professor sem vínculo ativo vê somente as avaliações que escreveu")
    void professorSemVinculoAtivoVeSomenteAsPropriasAvaliacoes() throws Exception {
        prepararAvaliacoesDeAlunoComVinculoAnterior();

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/avaliacoes")
                        .header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].descricao").value(AVALIACAO_PROFESSOR_B));
    }

    @Test
    @DisplayName("Professor sem vínculo e sem avaliações do aluno recebe lista vazia")
    void professorSemVinculoESemAvaliacoesRecebeListaVazia() throws Exception {
        prepararAvaliacoesDeAlunoComVinculoAnterior();

        mockMvc.perform(get(aluno(ALUNO_B1_ID) + "/avaliacoes")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Administrador vê todas as avaliações dos alunos")
    void administradorVeTodasAsAvaliacoes() throws Exception {
        prepararAvaliacoesDeAlunoComVinculoAnterior();

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/avaliacoes")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(aluno(ALUNO_B1_ID) + "/avaliacoes")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].descricao").value(AVALIACAO_ALUNO_B1));
    }

    // ---- Histórico de turmas (aluno com vínculo anterior) ----

    /** O Aluno A1 está na Turma A (ativo) e esteve na Turma B (vínculo anterior, inativo). */
    private void criarVinculoAnteriorComTurmaB() {
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, FALSE)", TURMA_B_ID, ALUNO_A1_ID);
    }

    @Test
    @DisplayName("Professor com vínculo ativo consulta o histórico completo de turmas do aluno")
    void professorAtualConsultaHistoricoCompletoDeTurmas() throws Exception {
        criarVinculoAnteriorComTurmaB();

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/turmas")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].nome", containsInAnyOrder("Turma A", "Turma B")));

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/turmas/historico")
                        .header(AUTHORIZATION, bearer(tokenProfessorA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].turmaId",
                        containsInAnyOrder(TURMA_A_ID.toString(), TURMA_B_ID.toString())));
    }

    @Test
    @DisplayName("Professor do vínculo anterior (inativo) não consulta o histórico de turmas do aluno")
    void professorDoVinculoAnteriorNaoConsultaHistoricoDeTurmas() throws Exception {
        criarVinculoAnteriorComTurmaB();

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/turmas")
                        .header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/turmas/historico")
                        .header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Professor sem nenhum vínculo com o aluno não consulta o histórico de turmas")
    void professorSemVinculoNaoConsultaHistoricoDeTurmas() throws Exception {
        mockMvc.perform(get(aluno(ALUNO_A2_ID) + "/turmas")
                        .header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(aluno(ALUNO_A2_ID) + "/turmas/historico")
                        .header(AUTHORIZATION, bearer(tokenProfessorB())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Administrador consulta o histórico de turmas de qualquer aluno")
    void administradorConsultaHistoricoDeTurmas() throws Exception {
        criarVinculoAnteriorComTurmaB();

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/turmas")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get(aluno(ALUNO_A1_ID) + "/turmas/historico")
                        .header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ---- Autenticação ausente, inválida ou expirada ----

    private List<MockHttpServletRequestBuilder> requisicoesProtegidas() {
        return List.of(
                get(ALUNOS),
                get(aluno(ALUNO_A1_ID)),
                get(aluno(ALUNO_A1_ID) + "/avaliacoes"),
                get(aluno(ALUNO_A1_ID) + "/turmas"),
                get(aluno(ALUNO_A1_ID) + "/turmas/historico"),
                patch(aluno(ALUNO_A1_ID) + "/turma")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpoTurma(TURMA_B_ID)));
    }

    private void verificarQueRetorna401ENadaMudou(String authorization) throws Exception {
        List<String> antes = snapshotVinculos();

        for (MockHttpServletRequestBuilder requisicao : requisicoesProtegidas()) {
            if (authorization != null) {
                requisicao.header(AUTHORIZATION, authorization);
            }
            mockMvc.perform(requisicao).andExpect(status().isUnauthorized());
        }

        assertThat(snapshotVinculos()).isEqualTo(antes);
    }

    @Test
    @DisplayName("Retorna 401 sem token nas rotas de alunos e nada é alterado")
    void retorna401SemToken() throws Exception {
        verificarQueRetorna401ENadaMudou(null);
    }

    @Test
    @DisplayName("Retorna 401 com token malformado nas rotas de alunos e nada é alterado")
    void retorna401ComTokenMalformado() throws Exception {
        verificarQueRetorna401ENadaMudou(bearer(tokenMalformado()));
    }

    @Test
    @DisplayName("Retorna 401 com assinatura inválida nas rotas de alunos e nada é alterado")
    void retorna401ComAssinaturaInvalida() throws Exception {
        verificarQueRetorna401ENadaMudou(bearer(tokenAssinaturaInvalida(PROFESSOR_A_EMAIL, "TEACHER")));
    }

    @Test
    @DisplayName("Retorna 401 com token expirado nas rotas de alunos e nada é alterado")
    void retorna401ComTokenExpirado() throws Exception {
        verificarQueRetorna401ENadaMudou(bearer(tokenExpirado(PROFESSOR_A_EMAIL, "TEACHER")));
    }
}
