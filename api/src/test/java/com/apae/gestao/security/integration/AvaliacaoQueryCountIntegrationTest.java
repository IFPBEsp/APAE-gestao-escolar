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
 * avaliações deve permanecer constante, independentemente da quantidade de itens.
 */
class AvaliacaoQueryCountIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final int POUCOS = 4;
    private static final int MUITOS = 40;

    private static final UUID[] ALUNOS = {ALUNO_A1_ID, ALUNO_A2_ID, ALUNO_B1_ID, ALUNO_B2_ID};
    private static final UUID[] PROFESSORES = {PROFESSOR_A_ID, PROFESSOR_A_ID, PROFESSOR_B_ID, PROFESSOR_B_ID};

    @DynamicPropertySource
    static void habilitarEstatisticas(DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> "true");
    }

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private void inserirAvaliacoes(int de, int ate) {
        for (int i = de; i < ate; i++) {
            jdbcTemplate.update("INSERT INTO gestao_escolar.avaliacoes "
                            + "(id, descricao, data_avaliacao, paciente_id, professor_id) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), "Avaliação " + i,
                    Timestamp.valueOf("2026-03-02 10:00:00").toLocalDateTime().plusMinutes(i),
                    ALUNOS[i % 4], PROFESSORES[i % 4]);
        }
    }

    private long consultas(String token, String rota) throws Exception {
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        estatisticas.clear();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        return estatisticas.getPrepareStatementCount();
    }

    private void verificarConstante(String token, String rota) throws Exception {
        inserirAvaliacoes(0, POUCOS);
        long comPoucos = consultas(token, rota);
        inserirAvaliacoes(POUCOS, MUITOS);
        long comMuitos = consultas(token, rota);
        System.out.println("QUERIES " + rota + ": " + POUCOS + " itens=" + comPoucos
                + ", " + MUITOS + " itens=" + comMuitos);
        assertEquals(comPoucos, comMuitos, "O número de queries cresce com a quantidade de itens");
    }

    @Test
    @DisplayName("Listagem geral do administrador executa quantidade constante de queries")
    void listagemGeralDoAdministradorTemQueriesConstantes() throws Exception {
        verificarConstante(tokenAdmin(), "/api/avaliacoes");
    }

    @Test
    @DisplayName("Listagem geral do professor executa quantidade constante de queries")
    void listagemGeralDoProfessorTemQueriesConstantes() throws Exception {
        verificarConstante(tokenProfessorA(), "/api/avaliacoes");
    }

    @Test
    @DisplayName("Listagem por aluno do administrador executa quantidade constante de queries")
    void listagemPorAlunoDoAdministradorTemQueriesConstantes() throws Exception {
        verificarConstante(tokenAdmin(), "/api/avaliacoes/alunos/" + ALUNO_A1_ID);
    }

    @Test
    @DisplayName("Listagem por aluno do professor executa quantidade constante de queries")
    void listagemPorAlunoDoProfessorTemQueriesConstantes() throws Exception {
        verificarConstante(tokenProfessorA(), "/api/avaliacoes/alunos/" + ALUNO_A1_ID);
    }

    @Test
    @DisplayName("Listagem por professor executa quantidade constante de queries")
    void listagemPorProfessorTemQueriesConstantes() throws Exception {
        verificarConstante(tokenProfessorA(), "/api/avaliacoes/professores/" + PROFESSOR_A_ID);
    }
}
