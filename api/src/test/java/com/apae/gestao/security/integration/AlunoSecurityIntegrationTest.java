package com.apae.gestao.security.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
