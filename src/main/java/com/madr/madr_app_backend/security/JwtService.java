package com.madr.madr_app_backend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey secretKey;
    private final long expirationMinutes;
    private final Clock clock;

    @Autowired
    public JwtService(
            @Value("${madr.jwt.secret}") String secret,
            @Value("${madr.jwt.expiration-minutes}") long expirationMinutes) {
                this(secret, expirationMinutes, Clock.systemUTC());
    }

    public JwtService(String secret, long expirationMinutes, Clock clock)
    {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMinutes = expirationMinutes;
        this.clock = clock;
    }

    public String gerarToken(AuthenticatedConta conta)
    {
        Instant agora = clock.instant();
        Instant expiracao = agora.plus(expirationMinutes, ChronoUnit.MINUTES);

        return Jwts.builder()
                .subject(conta.email())
                .claim("contaId", conta.id())
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .signWith(secretKey)
                .compact();
    }

    public AuthenticatedConta validarEExtrairConta(String token)
    {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Long id = claims.get("contaId", Long.class);
        String email = claims.getSubject();
        return new AuthenticatedConta(id, email);
    }
}
