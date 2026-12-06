package com.apae.gestao.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Date;

@Service
public class JwtService {

    @Value("${JWT_SECRET}")
    private String secret;

    @Value("${JWT_EXPIRATION}")
    private long expiration;

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes());
    }

    // Tempo de vida do token em segundos (usado como Max-Age do cookie de sessão)
    public long getExpirationSeconds() {
        return expiration / 1000;
    }

    // Gera o token
    public String generateToken(String subject, String role) {
        return Jwts.builder()
                .setSubject(subject) // normalmente o email
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // Extrai todas as claims do token
    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    // Pega o subject (email)
    public String extractSubject(String token) {
        return extractAllClaims(token).getSubject();
    }

    // Pega a role
    public String extractRole(String token) {
        return extractAllClaims(token).get("role", String.class);
    }

    // Verifica se o token é válido e não expirou
    public boolean isTokenValid(String token) {
        try {
            Claims claims = extractAllClaims(token);
            return !claims.getExpiration().before(new Date());
        } catch (Exception e) {
            return false;
        }
    }
}
