package com.apae.gestao.security.integration;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Evidência de medição da #540: o número de queries das listagens de
 * turmas e de alunos da turma deve permanecer constante.
 */
class TurmaQueryCountIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final int POUCOS = 4;
    private static final int MUITOS = 40;

    @DynamicPropertySource
    static void habilitarEstatisticas(DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> "true");
    }

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private void inserirTurmas(int de, int ate) {
        UUID[] professores = {PROFESSOR_A_ID, PROFESSOR_B_ID};
        UUID[] alunos = {ALUNO_A1_ID, ALUNO_A2_ID, ALUNO_B1_ID, ALUNO_B2_ID};
        for (int i = de; i < ate; i++) {
            UUID turmaId = UUID.randomUUID();
            jdbcTemplate.update("INSERT INTO gestao_escolar.turmas "
                    + "(id, nome, ano_criacao, turno, tipo, ativa, professor_id) "
                    + "VALUES (?, ?, 2026, 'MANHA', 'REGULAR', TRUE, ?)",
                    turmaId, "Turma extra " + i, i % 4 == 0 ? professores[1] : professores[0]);
            for (int j = 0; j < 3; j++) {
                jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                        + "VALUES (?, ?, ?)", turmaId, alunos[(i + j) % 4], j % 2 == 0);
            }
        }
    }

    private void inserirAlunosNaTurmaA(int de, int ate) {
        for (int i = de; i < ate; i++) {
            UUID alunoId = UUID.randomUUID();
            jdbcTemplate.update("INSERT INTO apae_geral.pacientes "
                    + "(id, nome_completo, data_de_nascimento, contato, cpf, is_aluno, is_apagado) "
                    + "VALUES (?, ?, DATE '2013-01-01', '(83) 90000-1000', ?, TRUE, FALSE)",
                    alunoId, "Aluno extra " + i, String.format("999.%03d.%03d-00", i / 1000, i % 1000));
            jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                    + "VALUES (?, ?, ?)", TURMA_A_ID, alunoId, i % 2 == 0);
        }
    }

    private long consultas(String token, String rota) throws Exception {
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        estatisticas.clear();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        return estatisticas.getPrepareStatementCount();
    }

    private void verificarConstante(String token, String rota, BiConsumer<Integer, Integer> inserir) throws Exception {
        inserir.accept(0, POUCOS);
        long comPoucos = consultas(token, rota);
        inserir.accept(POUCOS, MUITOS);
        long comMuitos = consultas(token, rota);
        System.out.println("QUERIES " + rota + ": " + POUCOS + " itens=" + comPoucos
                + ", " + MUITOS + " itens=" + comMuitos);
        assertEquals(comPoucos, comMuitos, "O número de queries cresce com a quantidade de itens");
    }

    @Test
    @DisplayName("Listagem de turmas do administrador executa quantidade constante de queries")
    void listagemDeTurmasDoAdministrador() throws Exception {
        verificarConstante(tokenAdmin(), "/api/turmas", this::inserirTurmas);
    }

    @Test
    @DisplayName("Listagem de turmas do professor executa quantidade constante de queries")
    void listagemDeTurmasDoProfessor() throws Exception {
        verificarConstante(tokenProfessorA(), "/api/turmas", this::inserirTurmas);
    }

    @Test
    @DisplayName("Listagem de alunos da turma executa quantidade constante de queries")
    void listagemDeAlunosDaTurma() throws Exception {
        verificarConstante(tokenAdmin(), "/api/turmas/" + TURMA_A_ID + "/alunos", this::inserirAlunosNaTurmaA);
    }

    @Test
    @DisplayName("Listagem de alunos ativos da turma executa quantidade constante de queries")
    void listagemDeAlunosAtivosDaTurma() throws Exception {
        verificarConstante(tokenAdmin(), "/api/turmas/" + TURMA_A_ID + "/alunos/ativos", this::inserirAlunosNaTurmaA);
    }

    @Test
    @DisplayName("Listagem de alunos inativos da turma executa quantidade constante de queries")
    void listagemDeAlunosInativosDaTurma() throws Exception {
        verificarConstante(tokenAdmin(), "/api/turmas/" + TURMA_A_ID + "/alunos/inativos", this::inserirAlunosNaTurmaA);
    }

    @Autowired
    private com.apae.gestao.service.TurmaService turmaService;

    private long consultasDiretasListarTodas() {
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        turmaService.listarTodas();
        estatisticas.clear();
        turmaService.listarTodas();
        return estatisticas.getPrepareStatementCount();
    }

    @Test
    @org.junit.jupiter.api.Disabled("Ativado junto com a correção de listarTodas e do filtro (#540)")
    @DisplayName("TurmaService.listarTodas executa quantidade constante de queries")
    void listarTodasDoServiceTemQueriesConstantes() {
        inserirTurmas(0, POUCOS);
        long comPoucos = consultasDiretasListarTodas();
        inserirTurmas(POUCOS, MUITOS);
        long comMuitos = consultasDiretasListarTodas();
        System.out.println("QUERIES listarTodas(): " + POUCOS + " itens=" + comPoucos
                + ", " + MUITOS + " itens=" + comMuitos);
        assertEquals(comPoucos, comMuitos, "O número de queries cresce com a quantidade de itens");
    }

    @Test
    @org.junit.jupiter.api.Disabled("Ativado junto com a correção de listarTodas e do filtro (#540)")
    @DisplayName("Listagem filtrada por id carrega apenas os vínculos da turma filtrada")
    void listagemFiltradaCarregaSoOsVinculosDaTurmaFiltrada() throws Exception {
        inserirTurmas(0, MUITOS);
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        estatisticas.clear();
        mockMvc.perform(get("/api/turmas?id=" + TURMA_A_ID).header(AUTHORIZATION, bearer(tokenAdmin())))
                .andExpect(status().isOk());
        long vinculosCarregados = estatisticas
                .getEntityStatistics("com.apae.gestao.entity.TurmaAluno").getLoadCount();
        System.out.println("VINCULOS carregados com filtro por id: " + vinculosCarregados);
        assertEquals(2L, vinculosCarregados, "A listagem filtrada leu vínculos de turmas fora do filtro");
    }
}
