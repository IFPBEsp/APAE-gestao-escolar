package com.apae.gestao.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Identidade do usuário autenticado, obtida a partir da sessão (cookie).")
public class SessaoResponseDTO {
    private String email;
    private String role;
    private UUID id;
}
