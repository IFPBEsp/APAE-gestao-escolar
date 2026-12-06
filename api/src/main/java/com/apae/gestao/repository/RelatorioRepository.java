package com.apae.gestao.repository;

import com.apae.gestao.entity.Professor;
import com.apae.gestao.entity.Relatorio;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface RelatorioRepository extends JpaRepository<Relatorio, UUID> {
    @EntityGraph(attributePaths = {"professor", "turma"})
    @org.springframework.data.jpa.repository.Query("SELECT r FROM Relatorio r")
    List<Relatorio> findAllComProfessorETurma();

    @EntityGraph(attributePaths = {"professor", "turma"})
    List<Relatorio> findByPacienteId(UUID pacienteId);

    @EntityGraph(attributePaths = {"professor", "turma"})
    List<Relatorio> findByPacienteIdAndProfessor(UUID pacienteId, Professor professor);
}