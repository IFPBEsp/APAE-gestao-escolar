package com.apae.gestao.config;

import com.apae.gestao.auth.service.AuthService;
import com.apae.gestao.controller.AuthController;
import com.apae.gestao.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, CorsConfig.class})
@TestPropertySource(properties = {
        "app.cors.allowed-origins=http://localhost:3000",
        "app.cors.allowed-methods=GET,POST,PUT,PATCH,DELETE,OPTIONS",
        "app.cors.allowed-headers=Authorization,Content-Type",
        "app.cors.exposed-headers=Authorization",
        "app.cors.allow-credentials=false"
})
@DisplayName("CORS - política única integrada ao Spring Security")
class CorsConfigTest {

    private static final String ROTA_PROTEGIDA = "/api/alunos";
    private static final String ORIGEM_AUTORIZADA = "http://localhost:3000";
    private static final String ORIGEM_NAO_AUTORIZADA = "http://site-malicioso.com";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private JwtService jwtService;

    @Test
    @DisplayName("Preflight de origem autorizada retorna origem, métodos e cabeçalhos permitidos")
    void preflightOrigemAutorizada() throws Exception {
        mockMvc.perform(options(ROTA_PROTEGIDA)
                        .header("Origin", ORIGEM_AUTORIZADA)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ORIGEM_AUTORIZADA))
                .andExpect(header().exists("Access-Control-Allow-Methods"))
                .andExpect(header().string("Access-Control-Allow-Headers", "Authorization"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }

    @Test
    @DisplayName("Preflight de origem não autorizada não recebe cabeçalhos permissivos")
    void preflightOrigemNaoAutorizada() throws Exception {
        mockMvc.perform(options(ROTA_PROTEGIDA)
                        .header("Origin", ORIGEM_NAO_AUTORIZADA)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Methods"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Headers"));
    }

    @Test
    @DisplayName("Preflight com cabeçalho não permitido é recusado")
    void preflightCabecalhoNaoPermitido() throws Exception {
        mockMvc.perform(options(ROTA_PROTEGIDA)
                        .header("Origin", ORIGEM_AUTORIZADA)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "X-Cabecalho-Qualquer"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    @DisplayName("Origem '*' combinada com credenciais falha na inicialização")
    void origemCuringaComCredenciaisNaoPermitido() {
        CorsConfig config = new CorsConfig();

        assertThatThrownBy(() -> config.corsConfigurationSource(
                "*", "GET,POST", "Authorization", "Authorization", true))
                .isInstanceOf(IllegalStateException.class);
    }
}
