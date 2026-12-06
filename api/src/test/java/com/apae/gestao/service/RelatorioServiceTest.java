package com.apae.gestao.service;

import com.apae.gestao.dto.relatorio.RelatorioRequestDTO;
import com.apae.gestao.dto.relatorio.RelatorioResponseDTO;
import com.apae.gestao.entity.AlunoView;
import com.apae.gestao.entity.Professor;
import com.apae.gestao.entity.Relatorio;
import com.apae.gestao.entity.Turma;
import com.apae.gestao.entity.TurmaAluno;
import com.apae.gestao.entity.Usuario;
import com.apae.gestao.repository.AlunoViewRepository;
import com.apae.gestao.repository.ProfessorRepository;
import com.apae.gestao.repository.RelatorioRepository;
import com.apae.gestao.repository.TurmaAlunoRepository;
import com.apae.gestao.repository.TurmaRepository;
import com.apae.gestao.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RelatorioService - Testes Unitários")
class RelatorioServiceTest {

    @Mock
    private RelatorioRepository relatorioRepository;

    @Mock
    private AlunoViewRepository alunoRepository;

    @Mock
    private ProfessorRepository professorRepository;

    @Mock
    private TurmaRepository turmaRepository;

    @Mock
    private TurmaAlunoRepository turmaAlunoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private RelatorioService relatorioService;

    private UUID relatorioId;
    private UUID alunoId;
    private UUID professorId;
    private UUID professorUsuarioId;
    private UUID turmaId;

    private AlunoView aluno;
    private Professor professor;
    private Turma turma;
    private TurmaAluno vinculo;
    private Usuario usuarioProfessor;
    private Relatorio relatorio;
    private RelatorioRequestDTO request;

    @BeforeEach
    void setUp() {
        relatorioId = UUID.randomUUID();
        alunoId = UUID.randomUUID();
        professorId = UUID.randomUUID();
        professorUsuarioId = UUID.randomUUID();
        turmaId = UUID.randomUUID();

        aluno = new AlunoView(
                alunoId,
                "Lucas Andrade",
                "111.222.333-44",
                LocalDate.of(2015, 8, 15),
                "(83) 99999-0000",
                null,
                true,
                false
        );

        professor = new Professor();
        professor.setId(professorId);
        professor.setUsuarioId(professorUsuarioId);

        turma = new Turma();
        turma.setId(turmaId);
        turma.setNome("Turma A");
        turma.setProfessor(professor);

        vinculo = new TurmaAluno();
        vinculo.setId(UUID.randomUUID());
        vinculo.setTurma(turma);
        vinculo.setPacienteId(alunoId);
        vinculo.setAtivo(true);

        usuarioProfessor = new Usuario();
        usuarioProfessor.setId(professorUsuarioId);
        usuarioProfessor.setEmail("maria@apae.org.br");
        usuarioProfessor.setNomeCompleto("Maria Silva");

        relatorio = new Relatorio();
        relatorio.setId(relatorioId);
        relatorio.setPacienteId(alunoId);
        relatorio.setAtividades("Atividades realizadas");
        relatorio.setHabilidades("Habilidades desenvolvidas");
        relatorio.setEstrategias("Estratégias utilizadas");
        relatorio.setRecursos("Recursos utilizados");
        relatorio.setCreatedAt(LocalDateTime.of(2026, 10, 17, 10, 0));
        relatorio.setProfessor(professor);
        relatorio.setTurma(turma);

        request = new RelatorioRequestDTO(
                "Novas atividades",
                "Melhoria na comunicação",
                "Reforço positivo",
                "Materiais adaptados",
                alunoId,
                turmaId,
                professorId
        );

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "maria@apae.org.br",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_TEACHER"))
                )
        );
        lenient().when(usuarioRepository.findByEmail("maria@apae.org.br")).thenReturn(Optional.of(usuarioProfessor));
        lenient().when(professorRepository.findByUsuarioId(professorUsuarioId)).thenReturn(Optional.of(professor));
        lenient().when(turmaAlunoRepository.findByTurmaAndPacienteId(turma, alunoId)).thenReturn(Optional.of(vinculo));
        lenient().when(turmaAlunoRepository.findAllByPacienteIdAndAtivoTrue(alunoId)).thenReturn(List.of(vinculo));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void configurarMapeamentoEmLote() {
        when(alunoRepository.findAllById(java.util.Set.of(alunoId))).thenReturn(List.of(aluno));
        when(usuarioRepository.findAllById(java.util.Set.of(professorUsuarioId)))
                .thenReturn(List.of(usuarioProfessor));
    }

    private void configurarMapeamentoDoRelatorio() {
        when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
        when(usuarioRepository.findById(professorUsuarioId))
                .thenReturn(Optional.of(usuarioProfessor));
    }

    @Nested
    @DisplayName("listarTodos")
    class ListarTodos {

        @Test
        @DisplayName("Deve retornar relatórios convertidos para DTO")
        void deveRetornarRelatoriosMapeadosParaDTO() {
            configurarMapeamentoEmLote();
            when(relatorioRepository.findAllComProfessorETurma()).thenReturn(List.of(relatorio));

            List<RelatorioResponseDTO> resultado = relatorioService.listarTodos();

            assertThat(resultado).hasSize(1);
            assertThat(resultado.get(0).getId()).isEqualTo(relatorioId);
            assertThat(resultado.get(0).getAlunoId()).isEqualTo(alunoId);
            assertThat(resultado.get(0).getAlunoNome()).isEqualTo("Lucas Andrade");
            assertThat(resultado.get(0).getAlunoDataNascimento())
                    .isEqualTo(LocalDate.of(2015, 8, 15));
            assertThat(resultado.get(0).getTurmaNome()).isEqualTo("Turma A");
            assertThat(resultado.get(0).getProfessorNome()).isEqualTo("Maria Silva");
            assertThat(resultado.get(0).getAtividades()).isEqualTo("Atividades realizadas");

            verify(relatorioRepository).findAllComProfessorETurma();
        }

        @Test
        @DisplayName("Deve retornar lista vazia quando não houver relatórios")
        void deveRetornarListaVaziaQuandoNaoExistiremRelatorios() {
            when(relatorioRepository.findAllComProfessorETurma()).thenReturn(List.of());

            List<RelatorioResponseDTO> resultado = relatorioService.listarTodos();

            assertThat(resultado).isEmpty();
        }

        @Test
        @DisplayName("Não deve listar relatório de outro professor apenas pelo vínculo com a turma antiga após transferência")
        void naoDeveListarRelatorioDeOutroProfessorApenasPorTurmaAntiga() {
            Professor outroProfessor = new Professor();
            outroProfessor.setId(UUID.randomUUID());
            relatorio.setProfessor(outroProfessor);
            when(relatorioRepository.findAllComProfessorETurma()).thenReturn(List.of(relatorio));

            List<RelatorioResponseDTO> resultado = relatorioService.listarTodos();

            assertThat(resultado).isEmpty();
        }
    }

    @Nested
    @DisplayName("buscarPorId")
    class BuscarPorId {

        @Test
        @DisplayName("Deve retornar relatório quando o ID existir")
        void deveRetornarRelatorioQuandoEncontrado() {
            configurarMapeamentoDoRelatorio();
            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));

            RelatorioResponseDTO resultado = relatorioService.buscarPorId(relatorioId);

            assertThat(resultado.getId()).isEqualTo(relatorioId);
            assertThat(resultado.getAtividades()).isEqualTo("Atividades realizadas");
            assertThat(resultado.getHabilidades()).isEqualTo("Habilidades desenvolvidas");
            assertThat(resultado.getEstrategias()).isEqualTo("Estratégias utilizadas");
            assertThat(resultado.getRecursos()).isEqualTo("Recursos utilizados");
            assertThat(resultado.getProfessorNome()).isEqualTo("Maria Silva");
        }

        @Test
        @DisplayName("Deve lançar exceção quando o relatório não existir")
        void deveLancarExcecaoQuandoRelatorioNaoExistir() {
            UUID idInexistente = UUID.randomUUID();
            when(relatorioRepository.findById(idInexistente))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.buscarPorId(idInexistente))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Relatório não encontrado");
        }

        @Test
        @DisplayName("Deve negar acesso quando professor da turma antiga tenta buscar relatório de outro professor sem vínculo ativo")
        void deveNegarAcessoPorTurmaAntigaSemVinculoAtivo() {
            Professor outroProfessor = new Professor();
            outroProfessor.setId(UUID.randomUUID());
            relatorio.setProfessor(outroProfessor);
            when(turmaAlunoRepository.findAllByPacienteIdAndAtivoTrue(alunoId)).thenReturn(List.of());
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            assertThatThrownBy(() -> relatorioService.buscarPorId(relatorioId))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((org.springframework.web.server.ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("Deve permitir leitura de relatório de outro professor quando houver vínculo ativo com o aluno")
        void devePermitirLeituraDeOutroProfessorComVinculoAtivo() {
            Professor outroProfessor = new Professor();
            outroProfessor.setId(UUID.randomUUID());
            outroProfessor.setUsuarioId(UUID.randomUUID());
            relatorio.setProfessor(outroProfessor);
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            RelatorioResponseDTO resultado = relatorioService.buscarPorId(relatorioId);

            assertThat(resultado.getId()).isEqualTo(relatorioId);
        }

        @Test
        @DisplayName("Deve permitir leitura de relatório próprio mesmo sem vínculo ativo com o aluno")
        void devePermitirLeituraPropriaSemVinculoAtivo() {
            configurarMapeamentoDoRelatorio();
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            RelatorioResponseDTO resultado = relatorioService.buscarPorId(relatorioId);

            assertThat(resultado.getId()).isEqualTo(relatorioId);
        }
    }

    @Nested
    @DisplayName("criar")
    class Criar {

        @Test
        @DisplayName("Deve criar relatório com os dados e associações informados")
        void deveCriarRelatorioComDadosCorretos() {
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(turmaRepository.findById(turmaId)).thenReturn(Optional.of(turma));
            when(usuarioRepository.findById(professorUsuarioId))
                    .thenReturn(Optional.of(usuarioProfessor));
            when(relatorioRepository.save(any(Relatorio.class))).thenAnswer(invocation -> {
                Relatorio salvo = invocation.getArgument(0);
                salvo.setId(relatorioId);
                salvo.setCreatedAt(LocalDateTime.of(2026, 10, 20, 10, 0));
                return salvo;
            });

            RelatorioResponseDTO resultado = relatorioService.criar(request);

            assertThat(resultado.getId()).isEqualTo(relatorioId);
            assertThat(resultado.getAlunoId()).isEqualTo(alunoId);
            assertThat(resultado.getAtividades()).isEqualTo("Novas atividades");
            assertThat(resultado.getHabilidades()).isEqualTo("Melhoria na comunicação");
            assertThat(resultado.getEstrategias()).isEqualTo("Reforço positivo");
            assertThat(resultado.getRecursos()).isEqualTo("Materiais adaptados");
            assertThat(resultado.getAlunoNome()).isEqualTo("Lucas Andrade");
            assertThat(resultado.getTurmaNome()).isEqualTo("Turma A");
            assertThat(resultado.getProfessorNome()).isEqualTo("Maria Silva");

            ArgumentCaptor<Relatorio> relatorioCaptor = ArgumentCaptor.forClass(Relatorio.class);
            verify(relatorioRepository).save(relatorioCaptor.capture());
            Relatorio enviado = relatorioCaptor.getValue();

            assertThat(enviado.getPacienteId()).isEqualTo(alunoId);
            assertThat(enviado.getProfessor()).isSameAs(professor);
            assertThat(enviado.getTurma()).isSameAs(turma);
            assertThat(enviado.getAtividades()).isEqualTo("Novas atividades");
            assertThat(enviado.getHabilidades()).isEqualTo("Melhoria na comunicação");
            assertThat(enviado.getEstrategias()).isEqualTo("Reforço positivo");
            assertThat(enviado.getRecursos()).isEqualTo("Materiais adaptados");
        }

        @Test
        @DisplayName("Deve lançar exceção quando o aluno não existir")
        void deveLancarExcecaoQuandoAlunoNaoExistir() {
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.criar(request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Aluno não encontrado");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar exceção quando o professor não existir")
        void deveLancarExcecaoQuandoProfessorNaoExistir() {
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(professorRepository.findByUsuarioId(professorUsuarioId))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.criar(request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Professor não encontrado");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar exceção quando a turma não existir")
        void deveLancarExcecaoQuandoTurmaNaoExistir() {
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(turmaRepository.findById(turmaId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.criar(request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Turma não encontrada");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar 403 quando o professor não possui vínculo com a turma")
        void deveLancar403QuandoProfessorSemVinculoComTurma() {
            Professor outroProfessor = new Professor();
            outroProfessor.setId(UUID.randomUUID());
            turma.setProfessor(outroProfessor);

            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(turmaRepository.findById(turmaId)).thenReturn(Optional.of(turma));

            assertThatThrownBy(() -> relatorioService.criar(request))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((org.springframework.web.server.ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN));

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }
    }

    @Nested
    @DisplayName("atualizar")
    class Atualizar {

        @Test
        @DisplayName("Deve atualizar a entidade existente com novos dados, aluno, professor e turma")
        void deveAtualizarRelatorioExistente() {
            // O relatório do setUp tem aluno, professor, turma e textos diferentes destes novos valores
            UUID novoAlunoId = UUID.randomUUID();
            UUID novoProfessorId = UUID.randomUUID();
            UUID novaTurmaId = UUID.randomUUID();

            AlunoView novoAluno = new AlunoView(
                    novoAlunoId,
                    "Pedro Souza",
                    "555.666.777-88",
                    LocalDate.of(2014, 3, 10),
                    "(83) 98888-0000",
                    null,
                    true,
                    false
            );

            Turma novaTurma = new Turma();
            novaTurma.setId(novaTurmaId);
            novaTurma.setNome("Turma B");
            novaTurma.setProfessor(professor);

            TurmaAluno novoVinculo = new TurmaAluno();
            novoVinculo.setId(UUID.randomUUID());
            novoVinculo.setTurma(novaTurma);
            novoVinculo.setPacienteId(novoAlunoId);
            novoVinculo.setAtivo(true);

            RelatorioRequestDTO novoRequest = new RelatorioRequestDTO(
                    "Atividades atualizadas",
                    "Habilidades atualizadas",
                    "Estratégias atualizadas",
                    "Recursos atualizados",
                    novoAlunoId,
                    novaTurmaId,
                    novoProfessorId
            );

            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));
            when(alunoRepository.findById(novoAlunoId)).thenReturn(Optional.of(novoAluno));
            when(turmaRepository.findById(novaTurmaId)).thenReturn(Optional.of(novaTurma));
            when(turmaAlunoRepository.findByTurmaAndPacienteId(novaTurma, novoAlunoId))
                    .thenReturn(Optional.of(novoVinculo));
            when(usuarioRepository.findById(professorUsuarioId))
                    .thenReturn(Optional.of(usuarioProfessor));
            when(relatorioRepository.save(any(Relatorio.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            RelatorioResponseDTO resultado = relatorioService.atualizar(relatorioId, novoRequest);

            ArgumentCaptor<Relatorio> relatorioCaptor = ArgumentCaptor.forClass(Relatorio.class);
            verify(relatorioRepository, times(1)).save(relatorioCaptor.capture());
            Relatorio enviado = relatorioCaptor.getValue();

            assertThat(enviado).isSameAs(relatorio);
            assertThat(enviado.getId()).isEqualTo(relatorioId);
            assertThat(enviado.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 10, 17, 10, 0));
            assertThat(enviado.getPacienteId()).isEqualTo(novoAlunoId);
            assertThat(enviado.getProfessor()).isSameAs(professor);
            assertThat(enviado.getTurma()).isSameAs(novaTurma);
            assertThat(enviado.getAtividades()).isEqualTo("Atividades atualizadas");
            assertThat(enviado.getHabilidades()).isEqualTo("Habilidades atualizadas");
            assertThat(enviado.getEstrategias()).isEqualTo("Estratégias atualizadas");
            assertThat(enviado.getRecursos()).isEqualTo("Recursos atualizados");

            assertThat(resultado.getId()).isEqualTo(relatorioId);
            assertThat(resultado.getAlunoId()).isEqualTo(novoAlunoId);
            assertThat(resultado.getAlunoNome()).isEqualTo("Pedro Souza");
            assertThat(resultado.getAlunoDataNascimento()).isEqualTo(LocalDate.of(2014, 3, 10));
            assertThat(resultado.getTurmaNome()).isEqualTo("Turma B");
            assertThat(resultado.getProfessorNome()).isEqualTo("Maria Silva");
            assertThat(resultado.getAtividades()).isEqualTo("Atividades atualizadas");
            assertThat(resultado.getHabilidades()).isEqualTo("Habilidades atualizadas");
            assertThat(resultado.getEstrategias()).isEqualTo("Estratégias atualizadas");
            assertThat(resultado.getRecursos()).isEqualTo("Recursos atualizados");
        }

        @Test
        @DisplayName("Deve lançar exceção quando o relatório não existir")
        void deveLancarExcecaoQuandoRelatorioNaoExistir() {
            UUID idInexistente = UUID.randomUUID();
            when(relatorioRepository.findById(idInexistente))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.atualizar(idInexistente, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Relatório não encontrado");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar exceção ao atualizar quando o aluno não existir")
        void deveLancarExcecaoAoAtualizarQuandoAlunoNaoExistir() {
            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.atualizar(relatorioId, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Aluno não encontrado");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar exceção ao atualizar quando o professor não existir")
        void deveLancarExcecaoAoAtualizarQuandoProfessorNaoExistir() {
            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));
            when(professorRepository.findByUsuarioId(professorUsuarioId))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.atualizar(relatorioId, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Professor não encontrado");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar exceção ao atualizar quando a turma não existir")
        void deveLancarExcecaoAoAtualizarQuandoTurmaNaoExistir() {
            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(turmaRepository.findById(turmaId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.atualizar(relatorioId, request))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Turma não encontrada");

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar 403 ao atualizar quando o aluno perdeu vínculo ativo com a turma original")
        void deveLancar403AoAtualizarQuandoPerdeuVinculoOriginal() {
            vinculo.setAtivo(false);
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            assertThatThrownBy(() -> relatorioService.atualizar(relatorioId, request))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((org.springframework.web.server.ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN));

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }

        @Test
        @DisplayName("Deve lançar 403 ao atualizar relatório de outro professor mesmo com vínculo ativo com o aluno")
        void deveLancar403AoAtualizarQuandoNaoAutor() {
            Professor outroProfessor = new Professor();
            outroProfessor.setId(UUID.randomUUID());
            relatorio.setProfessor(outroProfessor);
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            assertThatThrownBy(() -> relatorioService.atualizar(relatorioId, request))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((org.springframework.web.server.ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN));

            verify(relatorioRepository, never()).save(any(Relatorio.class));
        }
    }

    @Nested
    @DisplayName("deletar")
    class Deletar {

        @Test
        @DisplayName("Deve excluir relatório quando o ID existir")
        void deveExcluirRelatorioExistente() {
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            relatorioService.deletar(relatorioId);

            verify(relatorioRepository).findById(relatorioId);
            verify(relatorioRepository).deleteById(relatorioId);
        }

        @Test
        @DisplayName("Deve lançar exceção quando tentar excluir relatório inexistente")
        void deveLancarExcecaoAoExcluirRelatorioInexistente() {
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> relatorioService.deletar(relatorioId))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Relatório não encontrado");

            verify(relatorioRepository, never()).deleteById(any(UUID.class));
        }

        @Test
        @DisplayName("Deve lançar 403 ao deletar quando o aluno perdeu vínculo ativo com a turma original")
        void deveLancar403AoDeletarQuandoPerdeuVinculoOriginal() {
            vinculo.setAtivo(false);
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            assertThatThrownBy(() -> relatorioService.deletar(relatorioId))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((org.springframework.web.server.ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN));

            verify(relatorioRepository, never()).deleteById(any(UUID.class));
        }

        @Test
        @DisplayName("Deve lançar 403 ao deletar relatório de outro professor mesmo com vínculo ativo com o aluno")
        void deveLancar403AoDeletarQuandoNaoAutor() {
            Professor outroProfessor = new Professor();
            outroProfessor.setId(UUID.randomUUID());
            relatorio.setProfessor(outroProfessor);
            when(relatorioRepository.findById(relatorioId)).thenReturn(Optional.of(relatorio));

            assertThatThrownBy(() -> relatorioService.deletar(relatorioId))
                    .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                    .satisfies(ex -> assertThat(((org.springframework.web.server.ResponseStatusException) ex).getStatusCode())
                            .isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN));

            verify(relatorioRepository, never()).deleteById(any(UUID.class));
        }
    }

    @Nested
    @DisplayName("buscarPorAluno")
    class BuscarPorAluno {

        @Test
        @DisplayName("Deve retornar relatórios associados ao aluno")
        void deveRetornarRelatoriosDoAluno() {
            configurarMapeamentoEmLote();
            when(relatorioRepository.findByPacienteId(alunoId))
                    .thenReturn(List.of(relatorio));

            List<RelatorioResponseDTO> resultado =
                    relatorioService.buscarPorAluno(alunoId);

            assertThat(resultado).hasSize(1);
            assertThat(resultado.get(0).getAlunoId()).isEqualTo(alunoId);
            assertThat(resultado.get(0).getAlunoNome()).isEqualTo("Lucas Andrade");

            verify(relatorioRepository).findByPacienteId(alunoId);
        }

        @Test
        @DisplayName("Deve retornar lista vazia quando o aluno não possuir relatórios")
        void deveRetornarListaVaziaQuandoAlunoNaoPossuirRelatorios() {
            when(relatorioRepository.findByPacienteId(alunoId)).thenReturn(List.of());

            List<RelatorioResponseDTO> resultado =
                    relatorioService.buscarPorAluno(alunoId);

            assertThat(resultado).isEmpty();
        }

        @Test
        @DisplayName("Deve retornar apenas relatórios de autoria do professor quando não houver vínculo ativo com o aluno")
        void deveRetornarApenasAutoriaQuandoSemVinculoAtivo() {
            configurarMapeamentoEmLote();
            when(turmaAlunoRepository.findAllByPacienteIdAndAtivoTrue(alunoId)).thenReturn(List.of());
            when(relatorioRepository.findByPacienteIdAndProfessor(alunoId, professor))
                    .thenReturn(List.of(relatorio));

            List<RelatorioResponseDTO> resultado = relatorioService.buscarPorAluno(alunoId);

            assertThat(resultado).hasSize(1);
            assertThat(resultado.get(0).getId()).isEqualTo(relatorioId);
            verify(relatorioRepository).findByPacienteIdAndProfessor(alunoId, professor);
            verify(relatorioRepository, never()).findByPacienteId(any());
        }
    }

    @Nested
    @DisplayName("Mapeamento do DTO")
    class MapeamentoDTO {

        @Test
        @DisplayName("Deve permitir dados opcionais quando aluno ou professor não forem encontrados")
        void devePermitirDadosOpcionaisAusentes() {
            SecurityContextHolder.clearContext();
            relatorio.setProfessor(null);
            relatorio.setTurma(null);

            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.empty());

            RelatorioResponseDTO resultado = relatorioService.buscarPorId(relatorioId);

            assertThat(resultado.getId()).isEqualTo(relatorioId);
            assertThat(resultado.getAlunoNome()).isNull();
            assertThat(resultado.getAlunoDataNascimento()).isNull();
            assertThat(resultado.getTurmaNome()).isNull();
            assertThat(resultado.getProfessorNome()).isNull();

            verifyNoInteractions(usuarioRepository);
        }

        @Test
        @DisplayName("Deve retornar nome do professor nulo quando o usuário não existir")
        void deveRetornarNomeProfessorNuloQuandoUsuarioNaoExistir() {
            when(relatorioRepository.findById(relatorioId))
                    .thenReturn(Optional.of(relatorio));
            when(alunoRepository.findById(alunoId)).thenReturn(Optional.of(aluno));
            when(usuarioRepository.findById(professorUsuarioId))
                    .thenReturn(Optional.empty());

            RelatorioResponseDTO resultado = relatorioService.buscarPorId(relatorioId);

            assertThat(resultado.getAlunoNome()).isEqualTo("Lucas Andrade");
            assertThat(resultado.getProfessorNome()).isNull();
        }
    }
}
