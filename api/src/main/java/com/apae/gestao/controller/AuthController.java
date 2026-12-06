package com.apae.gestao.controller;

import com.apae.gestao.dto.auth.LoginRequestDTO;
import com.apae.gestao.dto.auth.LoginResponseDTO;
import com.apae.gestao.dto.auth.PrimeiroAcessoRequestDTO;
import com.apae.gestao.dto.auth.RedefinirSenhaRequestDTO;
import com.apae.gestao.dto.auth.SessaoResponseDTO;
import com.apae.gestao.auth.service.AuthService;
import com.apae.gestao.security.AuthCookieService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService authCookieService;

    public AuthController(AuthService authService, AuthCookieService authCookieService) {
        this.authService = authService;
        this.authCookieService = authCookieService;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Login de usuário",
            description = "Realiza login de administrador ou professor. O token JWT é entregue em cookie HttpOnly (não vem no corpo). Professores em primeiro acesso devem informar o CPF (somente dígitos) como senha. " +
                    "Se o professor estiver em primeiro acesso, a API retornará 403 com a mensagem \"PRIMEIRO_ACESSO\" para que o front redirecione para a tela de definição de nova senha."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login realizado com sucesso"),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas"),
            @ApiResponse(responseCode = "403", description = "Primeiro acesso pendente (\"PRIMEIRO_ACESSO\")")
    })
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO request) {

        LoginResponseDTO response = authService.login(request);

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookieService.criar(response.getToken()).toString())
                .body(response);
    }

    @GetMapping("/me")
    @Operation(
            summary = "Identidade da sessão atual",
            description = "Retorna e-mail, papel e id do usuário autenticado pelo cookie de sessão."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sessão válida"),
            @ApiResponse(responseCode = "401", description = "Sem sessão ou sessão inválida/expirada")
    })
    public ResponseEntity<SessaoResponseDTO> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String role = authentication.getAuthorities().stream()
                .findFirst()
                .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        return ResponseEntity.ok(authService.obterSessao(authentication.getName(), role));
    }

    @PostMapping("/logout")
    @Operation(
            summary = "Encerrar sessão",
            description = "Remove o cookie de sessão com os mesmos atributos usados na criação."
    )
    @ApiResponse(responseCode = "204", description = "Sessão encerrada")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookieService.expirar().toString())
                .build();
    }

    @PostMapping("/primeiro-acesso")
    @Operation(
            summary = "Conclusão do primeiro acesso do professor",
            description = "Endpoint utilizado após o login retornar 403 com mensagem \"PRIMEIRO_ACESSO\". " +
                    "Recebe o e-mail do professor e a nova senha definitiva, atualizando o cadastro e marcando o campo primeiroAcesso como false."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Senha definida com sucesso e primeiro acesso concluído"),
            @ApiResponse(responseCode = "400", description = "Primeiro acesso já foi realizado anteriormente"),
            @ApiResponse(responseCode = "404", description = "Professor não encontrado para o e-mail informado")
    })
    public ResponseEntity<Void> primeiroAcesso(
            @RequestBody PrimeiroAcessoRequestDTO request
    ) {
        authService.primeiroAcesso(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/redefinir-senha")
    @Operation(
            summary = "Solicitar redefinição de senha para professores",
            description = "Recebe o e-mail e o CPF do professor. Se os dados baterem com o banco de dados, o status de 'primeiro acesso' do professor é reativado, permitindo que ele defina uma nova senha."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Solicitação processada com sucesso (primeiro acesso reativado)"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos (CPF incorreto ou dados em branco)"),
            @ApiResponse(responseCode = "404", description = "Professor não encontrado para o e-mail informado")
    })
    public ResponseEntity<Void> redefinirSenha(@Valid @RequestBody RedefinirSenhaRequestDTO request) {

        authService.redefinirSenha(request);

        return ResponseEntity.ok().build();
    }
}
