package com.gestionnaire.gestion.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final long dureeMillis;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-heures:8}") long expirationHeures
    ) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret (JWT_SECRET) doit contenir au moins 32 caractères.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.dureeMillis = expirationHeures * 3600 * 1000;
    }

    public String generateToken(Long userId, String role) {
        return Jwts.builder()
                .subject(userId.toString())
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + dureeMillis))
                .signWith(key)
                .compact();
    }

    public Claims parseToken(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
        if (invalidesAvant > 0 && claims.getIssuedAt() != null && claims.getIssuedAt().getTime() < invalidesAvant) {
            throw new IllegalStateException("Session fermée après une restauration de la base.");
        }
        return claims;
    }

    /** Date (à la seconde) avant laquelle les tokens émis sont refusés. */
    private volatile long invalidesAvant = 0;

    /** Déconnecte toutes les sessions en cours (après une restauration, les comptes ont pu changer). */
    public void revoquerTout() {
        long maintenant = System.currentTimeMillis();
        invalidesAvant = maintenant - (maintenant % 1000);
    }
}
