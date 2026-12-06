package com.apae.gestao.security.integration;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Evidência de medição da #540: o número de queries da consulta de chamada
 * deve permanecer constante, independentemente da quantidade de alunos.
 */
@org.junit.jupiter.api.Disabled("Ativado junto com a correção do N+1 (#540)")
class PresencaQueryCountIntegrationTest extends AbstractSecurityIntegrationTest {

    private static final int POUCOS = 4;
    private static final int MUITOS = 40;
    private static final String DATA = "2026-03-02";
    private static final UUID AULA_ID = UUID.fromString("a5000000-0000-4000-8000-0000000000f1");

    @DynamicPropertySource
    static void habilitarEstatisticas(DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> "true");
    }

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @BeforeEach
    void prepararAula() {
        jdbcTemplate.update("INSERT INTO gestao_escolar.aulas (id, turma_id, data, descricao) "
                + "VALUES (?, ?, ?, ?)", AULA_ID, TURMA_A_ID, Date.valueOf(DATA), "Aula de medição");
    }

    private void inserirAlunos(int de, int ate) {
        for (int i = de; i < ate; i++) {
            UUID alunoId = UUID.randomUUID();
            jdbcTemplate.update("INSERT INTO apae_geral.pacientes "
                    + "(id, nome_completo, data_de_nascimento, contato, cpf, is_aluno, is_apagado) "
                    + "VALUES (?, ?, DATE '2013-01-01', '(83) 90000-1000', ?, TRUE, FALSE)",
                    alunoId, "Aluno extra " + i, String.format("777.%03d.%03d-00", i / 1000, i % 1000));
            jdbcTemplate.update("INSERT INTO gestao_escolar.turma_aluno (turma_id, paciente_id, ativo) "
                    + "VALUES (?, ?, TRUE)", TURMA_A_ID, alunoId);
            jdbcTemplate.update("INSERT INTO gestao_escolar.presencas (id, aula_id, paciente_id, faltou) "
                    + "VALUES (?, ?, ?, ?)", UUID.randomUUID(), AULA_ID, alunoId, i % 2 == 0);
        }
    }

    private long consultas(String token, String rota) throws Exception {
        Statistics estatisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        estatisticas.clear();
        mockMvc.perform(get(rota).header(AUTHORIZATION, bearer(token))).andExpect(status().isOk());
        return estatisticas.getPrepareStatementCount();
    }

    private void verificarConstante(String token) throws Exception {
        String rota = "/api/presencas/chamadas/turmas/" + TURMA_A_ID + "?data=" + DATA;
        inserirAlunos(0, POUCOS);
        long comPoucos = consultas(token, rota);
        inserirAlunos(POUCOS, MUITOS);
        long comMuitos = consultas(token, rota);
        System.out.println("QUERIES chamada: " + POUCOS + " itens=" + comPoucos
                + ", " + MUITOS + " itens=" + comMuitos);
        assertEquals(comPoucos, comMuitos, "O número de queries cresce com a quantidade de itens");
    }

    @Test
    @DisplayName("Consulta de chamada do administrador executa quantidade constante de queries")
    void chamadaDoAdministrador() throws Exception {
        verificarConstante(tokenAdmin());
    }

    @Test
    @DisplayName("Consulta de chamada do professor executa quantidade constante de queries")
    void chamadaDoProfessor() throws Exception {
        verificarConstante(tokenProfessorA());
    }
}
