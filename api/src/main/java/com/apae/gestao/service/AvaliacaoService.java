package com.apae.gestao.service;

import com.apae.gestao.dto.avaliacao.AvaliacaoRequestDTO;
import com.apae.gestao.dto.avaliacao.AvaliacaoResponseDTO;
import com.apae.gestao.entity.AlunoView;
import com.apae.gestao.entity.Avaliacao;
import com.apae.gestao.entity.Professor;
import com.apae.gestao.entity.Turma;
import com.apae.gestao.entity.TurmaAluno;
import com.apae.gestao.entity.Usuario;
import com.apae.gestao.repository.AlunoViewRepository;
import com.apae.gestao.repository.AvaliacaoRepository;
import com.apae.gestao.repository.ProfessorRepository;
import com.apae.gestao.repository.TurmaAlunoRepository;
import com.apae.gestao.repository.UsuarioRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvaliacaoService {

    private static final String ALUNO_NAO_ENCONTRADO = "Aluno não encontrado";
    private static final String PROFESSOR_NAO_ENCONTRADO = "Professor não encontrado";
    private static final String SEM_TURMA_ATIVA = "Sem Turma Ativa";

    private final AvaliacaoRepository avaliacaoRepository;
    private final AlunoViewRepository alunoRepository;
    private final ProfessorRepository professorRepository;
    private final TurmaAlunoRepository turmaAlunoRepository;
    private final UsuarioRepository usuarioRepository;

    /** Dados auxiliares dos DTOs, carregados uma única vez por requisição. */
    private record DadosEmLote(
            Map<UUID, String> nomesAlunos,
            Map<UUID, String> nomesUsuarios,
            Map<UUID, List<TurmaAluno>> vinculosAtivos) {
    }

    @Transactional
    public AvaliacaoResponseDTO criar(AvaliacaoRequestDTO dto) {
        alunoRepository.findById(dto.getAlunoId())
                .orElseThrow(() -> new EntityNotFoundException(ALUNO_NAO_ENCONTRADO));
        Professor professor = obterProfessorAutenticado();
        validarVinculoProfessorComAluno(professor, dto.getAlunoId());

        Avaliacao avaliacao = Avaliacao.builder()
                .descricao(dto.getDescricao())
                .pacienteId(dto.getAlunoId())
                .professor(professor)
                .build();

        return toResponse(avaliacaoRepository.save(avaliacao));
    }

    @Transactional(readOnly = true)
    public List<AvaliacaoResponseDTO> listarTodas() {
        List<Avaliacao> avaliacoes = avaliacaoRepository.findAllByOrderByDataAvaliacaoDesc();
        Professor professorAutenticado = isProfessorAutenticado() ? obterProfessorAutenticado() : null;
        if (avaliacoes.isEmpty()) {
            return List.of();
        }
        DadosEmLote dados = carregarEmLote(avaliacoes);
        return avaliacoes.stream()
                .filter(av -> professorAutenticado == null
                        || isAvaliacaoAcessivelPeloProfessor(av, professorAutenticado, dados))
                .map(av -> toResponse(av, dados))
                .toList();
    }

    @Transactional(readOnly = true)
    public AvaliacaoResponseDTO buscarPorId(UUID id) {
        Avaliacao avaliacao = avaliacaoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Avaliação não encontrada"));
        if (isProfessorAutenticado()) {
            Professor professor = obterProfessorAutenticado();
            if (!isAvaliacaoAcessivelPeloProfessor(avaliacao, professor)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado a esta avaliação");
            }
        }
        return toResponse(avaliacao);
    }

    @Transactional(readOnly = true)
    public List<AvaliacaoResponseDTO> listarPorAluno(UUID alunoId) {
        alunoRepository.findById(alunoId)
                .orElseThrow(() -> new EntityNotFoundException(ALUNO_NAO_ENCONTRADO));
        if (isProfessorAutenticado()) {
            Professor professor = obterProfessorAutenticado();
            List<Avaliacao> avaliacoes = isAlunoVinculadoAoProfessor(alunoId, professor.getId())
                    ? avaliacaoRepository.findByPacienteIdOrderByDataAvaliacaoDesc(alunoId)
                    : avaliacaoRepository.findByPacienteIdAndProfessorOrderByDataAvaliacaoDesc(alunoId, professor);
            return toResponses(avaliacoes);
        }
        return toResponses(avaliacaoRepository.findByPacienteIdOrderByDataAvaliacaoDesc(alunoId));
    }

    @Transactional(readOnly = true)
    public List<AvaliacaoResponseDTO> listarPorProfessor(UUID professorId) {
        if (isProfessorAutenticado()) {
            Professor professorAutenticado = obterProfessorAutenticado();
            if (!professorAutenticado.getId().equals(professorId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Não é permitido consultar avaliações de outro professor");
            }
        }
        Professor professor = professorRepository.findById(professorId)
                .orElseThrow(() -> new EntityNotFoundException(PROFESSOR_NAO_ENCONTRADO));
        return toResponses(avaliacaoRepository.findByProfessorOrderByDataAvaliacaoDesc(professor));
    }

    @Transactional
    public AvaliacaoResponseDTO atualizar(UUID id, AvaliacaoRequestDTO dto) {
        Avaliacao avaliacao = avaliacaoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Avaliação não encontrada"));

        Professor professor = obterProfessorAutenticado();
        validarAutoriaAvaliacao(avaliacao, professor);
        validarVinculoProfessorComAluno(professor, avaliacao.getPacienteId());

        alunoRepository.findById(dto.getAlunoId())
                .orElseThrow(() -> new EntityNotFoundException(ALUNO_NAO_ENCONTRADO));
        validarVinculoProfessorComAluno(professor, dto.getAlunoId());

        avaliacao.setDescricao(dto.getDescricao());
        avaliacao.setPacienteId(dto.getAlunoId());
        avaliacao.setProfessor(professor);

        return toResponse(avaliacaoRepository.save(avaliacao));
    }

    @Transactional
    public void deletar(UUID id) {
        Avaliacao avaliacao = avaliacaoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Avaliação não encontrada"));
        Professor professor = obterProfessorAutenticado();
        validarAutoriaAvaliacao(avaliacao, professor);
        validarVinculoProfessorComAluno(professor, avaliacao.getPacienteId());
        avaliacaoRepository.deleteById(id);
    }

    private Professor obterProfessorAutenticado() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não autenticado");
        }
        Usuario usuario = usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new EntityNotFoundException(PROFESSOR_NAO_ENCONTRADO));
        return professorRepository.findByUsuarioId(usuario.getId())
                .orElseThrow(() -> new EntityNotFoundException(PROFESSOR_NAO_ENCONTRADO));
    }

    private boolean isProfessorAutenticado() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TEACHER".equals(a.getAuthority()));
    }

    private void validarVinculoProfessorComAluno(Professor professor, UUID alunoId) {
        if (!isAlunoVinculadoAoProfessor(alunoId, professor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Professor não possui vínculo com o aluno informado");
        }
    }

    private boolean isAlunoVinculadoAoProfessor(UUID alunoId, UUID professorId) {
        return possuiVinculo(turmaAlunoRepository.findAllByPacienteIdAndAtivoTrue(alunoId), professorId);
    }

    private boolean possuiVinculo(List<TurmaAluno> vinculosAtivos, UUID professorId) {
        return vinculosAtivos.stream()
                .map(TurmaAluno::getTurma)
                .anyMatch(turma -> turma != null
                        && turma.getProfessor() != null
                        && professorId.equals(turma.getProfessor().getId()));
    }

    private boolean isAvaliacaoAcessivelPeloProfessor(Avaliacao avaliacao, Professor professor) {
        return isAlunoVinculadoAoProfessor(avaliacao.getPacienteId(), professor.getId())
                || isAutor(avaliacao, professor);
    }

    private boolean isAvaliacaoAcessivelPeloProfessor(Avaliacao avaliacao, Professor professor, DadosEmLote dados) {
        List<TurmaAluno> vinculos = dados.vinculosAtivos().getOrDefault(avaliacao.getPacienteId(), List.of());
        return possuiVinculo(vinculos, professor.getId()) || isAutor(avaliacao, professor);
    }

    private boolean isAutor(Avaliacao avaliacao, Professor professor) {
        return avaliacao.getProfessor() != null && professor.getId().equals(avaliacao.getProfessor().getId());
    }

    private void validarAutoriaAvaliacao(Avaliacao avaliacao, Professor professor) {
        if (avaliacao.getProfessor() == null || !professor.getId().equals(avaliacao.getProfessor().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você não tem permissão para alterar ou excluir esta avaliação");
        }
    }

    private DadosEmLote carregarEmLote(List<Avaliacao> avaliacoes) {
        Set<UUID> alunoIds = new HashSet<>();
        Set<UUID> usuarioIds = new HashSet<>();
        for (Avaliacao avaliacao : avaliacoes) {
            alunoIds.add(avaliacao.getPacienteId());
            if (avaliacao.getProfessor() != null) {
                usuarioIds.add(avaliacao.getProfessor().getUsuarioId());
            }
        }

        Map<UUID, String> nomesAlunos = new HashMap<>();
        alunoRepository.findAllById(alunoIds)
                .forEach(aluno -> nomesAlunos.put(aluno.getId(), aluno.getNomeCompleto()));

        Map<UUID, String> nomesUsuarios = new HashMap<>();
        usuarioRepository.findAllById(usuarioIds)
                .forEach(usuario -> nomesUsuarios.put(usuario.getId(), usuario.getNomeCompleto()));

        Map<UUID, List<TurmaAluno>> vinculosAtivos = turmaAlunoRepository
                .findAllByPacienteIdInAndAtivoTrue(alunoIds)
                .stream()
                .collect(Collectors.groupingBy(TurmaAluno::getPacienteId));

        return new DadosEmLote(nomesAlunos, nomesUsuarios, vinculosAtivos);
    }

    private List<AvaliacaoResponseDTO> toResponses(List<Avaliacao> avaliacoes) {
        if (avaliacoes.isEmpty()) {
            return List.of();
        }
        DadosEmLote dados = carregarEmLote(avaliacoes);
        return avaliacoes.stream()
                .map(av -> toResponse(av, dados))
                .toList();
    }

    private AvaliacaoResponseDTO toResponse(Avaliacao avaliacao, DadosEmLote dados) {
        Professor professor = avaliacao.getProfessor();
        String nomeProfessor = professor == null ? null : dados.nomesUsuarios().get(professor.getUsuarioId());
        String turma = dados.vinculosAtivos().getOrDefault(avaliacao.getPacienteId(), List.of())
                .stream()
                .findFirst()
                .map(TurmaAluno::getTurma)
                .map(this::formatarTurma)
                .orElse(SEM_TURMA_ATIVA);
        return AvaliacaoResponseDTO.fromEntity(
                avaliacao,
                dados.nomesAlunos().get(avaliacao.getPacienteId()),
                nomeProfessor,
                turma
        );
    }

    private AvaliacaoResponseDTO toResponse(Avaliacao avaliacao) {
        return AvaliacaoResponseDTO.fromEntity(
                avaliacao,
                alunoRepository.findById(avaliacao.getPacienteId()).map(AlunoView::getNomeCompleto).orElse(null),
                nomeProfessor(avaliacao.getProfessor()),
                turmaCompleta(avaliacao.getPacienteId())
        );
    }

    private String turmaCompleta(UUID pacienteId) {
        return turmaAlunoRepository.findAllByPacienteIdAndAtivoTrue(pacienteId)
                .stream()
                .findFirst()
                .map(TurmaAluno::getTurma)
                .map(this::formatarTurma)
                .orElse(SEM_TURMA_ATIVA);
    }

    private String formatarTurma(Turma turma) {
        return turma.getNome() + " - " + turma.getTurno();
    }

    private String nomeProfessor(Professor professor) {
        if (professor == null) {
            return null;
        }
        return usuarioRepository.findById(professor.getUsuarioId())
                .map(Usuario::getNomeCompleto)
                .orElse(null);
    }
}
