package com.apae.gestao.security.integration;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Timestamp;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Evidência de medição da #540: o número de queries das listagens de
 * relatórios deve permanecer constante, independentemente da quantidade de itens.
 */
@org.junit.jupiter.api.Disabled("Ativado junto com a correção do N+1 (#540)")
class RelatorioQueryCountIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final int POUCOS = 4;
    private static final int MUITOS = 40;

    private static final UUID[] ALUNOS = {ALUNO_A1_ID, ALUNO_A2_ID, ALUNO_B1_ID, ALUNO_B2_ID};
    private static final UUID[] PROFESSORES = {PROFESSOR_A_ID, PROFESSOR_A_ID, PROFESSOR_B_ID, PROFESSOR_B_ID};
    private static final UUID[] TURMAS = {TURMA_A_ID, TURMA_A_ID, TURMA_B_ID, TURMA_B_ID};

    @DynamicPropertySource
    static void habilitarEstatisticas(DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> "true");
    }

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private void inserirRelatorios(int de, int ate, boolean todosDoAlunoA1) {
        for (int i = de; i < ate; i++) {
            UUID aluno = todosDoAlunoA1 ? ALUNO_A1_ID : novoAluno(i);
            jdbcTemplate.update("INSERT INTO gestao_escolar.relatorios "
                            + "(id, atividades, habilidades, estrategias, recursos, created_at, "
                            + "paciente_id, professor_id, turma_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID(), "Atividades " + i, "Habilidades " + i, "Estratégias " + i,
                    "Recursos " + i, Timestamp.valueOf("2026-03-02 10:00:00"),
                    aluno, PROFESSORES[i % 4], TURMAS[i % 4]);
        }
    }

    private UUID novoAluno(int i) {
        UUID alunoId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO apae_geral.pacientes "
                + "(id, nome_completo, data_de_nascimento, contato, cpf, is_aluno, is_apagado) "
                + "VALUES (?, ?, DATE '2013-01-01', '(83) 90000-1000', ?, TRUE, FALSE)",
                alunoId, "Aluno extra " + i, String.format("888.%03d.%03d-00", i / 1000, i % 1000));
        jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                + "VALUES (?, ?, TRUE)", TURMAS[i % 4], alunoId);
        return alunoId;
    }

    private long consultas(String token, String rota) throws Exception {
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        estatisticas.clear();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        return estatisticas.getPrepareStatementCount();
    }

    private void verificarConstante(String token, String rota, boolean todosDoAlunoA1) throws Exception {
        inserirRelatorios(0, POUCOS, todosDoAlunoA1);
        long comPoucos = consultas(token, rota);
        inserirRelatorios(POUCOS, MUITOS, todosDoAlunoA1);
        long comMuitos = consultas(token, rota);
        System.out.println("QUERIES " + rota + ": " + POUCOS + " itens=" + comPoucos
                + ", " + MUITOS + " itens=" + comMuitos);
        assertEquals(comPoucos, comMuitos, "O número de queries cresce com a quantidade de itens");
    }

    @Test
    @DisplayName("Listagem geral do administrador executa quantidade constante de queries")
    void listagemGeralDoAdministrador() throws Exception {
        verificarConstante(tokenAdmin(), "/api/relatorios", false);
    }

    @Test
    @DisplayName("Listagem geral do professor executa quantidade constante de queries")
    void listagemGeralDoProfessor() throws Exception {
        verificarConstante(tokenProfessorA(), "/api/relatorios", false);
    }

    @Test
    @DisplayName("Listagem por aluno do administrador executa quantidade constante de queries")
    void listagemPorAlunoDoAdministrador() throws Exception {
        verificarConstante(tokenAdmin(), "/api/relatorios/alunos/" + ALUNO_A1_ID, true);
    }

    @Test
    @DisplayName("Listagem por aluno do professor executa quantidade constante de queries")
    void listagemPorAlunoDoProfessor() throws Exception {
        verificarConstante(tokenProfessorA(), "/api/relatorios/alunos/" + ALUNO_A1_ID, true);
    }
}
