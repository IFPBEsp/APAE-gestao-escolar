package com.apae.gestao.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Centraliza a criação e a remoção do cookie de sessão.
 * O cookie é HttpOnly (inacessível ao JavaScript) e usa os mesmos atributos
 * na criação e na remoção, para que o navegador sempre o substitua corretamente.
 */
@Component
public class AuthCookieService {

    public static final String COOKIE_NAME = "apae_session";

    private final JwtService jwtService;
    private final boolean secure;
    private final String path;

    public AuthCookieService(
            JwtService jwtService,
            @Value("${auth.cookie.secure:false}") boolean secure,
            @Value("${auth.cookie.path:/gestao-escolar}") String path
    ) {
        this.jwtService = jwtService;
        this.secure = secure;
        this.path = path;
    }

    public ResponseCookie criar(String token) {
        return base(token)
                .maxAge(Duration.ofSeconds(jwtService.getExpirationSeconds()))
                .build();
    }

    public ResponseCookie expirar() {
        return base("")
                .maxAge(Duration.ZERO)
                .build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(COOKIE_NAME, valor)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(path);
    }
}
