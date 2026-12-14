package com.madr.madr_app_backend.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "chave-secreta-de-teste-com-pelo-menos-32-bytes";
    private static final String OUTRA_SECRET = "outra-chave-secreta-diferente-com-32-bytes!!";
    private static final Instant INSTANTE_BASE = Instant.parse("2026-11-23T12:00:00Z");

    @Test
    @DisplayName("Deve gerar token JWT válido e extrair id e e-mail da conta")
    void deveGerarEValidarTokenExtraindoIdEEmail() {
        Clock clockFixo = Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC);
        JwtService jwtService = new JwtService(SECRET, 60, clockFixo);
        AuthenticatedConta esperado = new AuthenticatedConta(42L, "machado@madr.com");

        String token = jwtService.gerarToken(esperado);

        assertThat(token).isNotBlank();
        assertThat(token.split("\\.")).hasSize(3);

        AuthenticatedConta extraido = jwtService.validarEExtrairConta(token);
        assertThat(extraido).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Deve rejeitar token expirado lançando ExpiredJwtException")
    void deveRejeitarTokenExpirado() {
        Clock clockEmissao = Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC);
        JwtService emissor = new JwtService(SECRET, 60, clockEmissao);
        String token = emissor.gerarToken(new AuthenticatedConta(1L, "clarice@madr.com"));

        Clock clockAposExpiracao = Clock.offset(clockEmissao, Duration.ofMinutes(61));
        JwtService validadorNoFuturo = new JwtService(SECRET, 60, clockAposExpiracao);

        assertThatThrownBy(() -> validadorNoFuturo.validarEExtrairConta(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("Deve rejeitar token com payload adulterado lançando SignatureException")
    void deveRejeitarTokenComPayloadAdulterado() {
        Clock clockFixo = Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC);
        JwtService jwtService = new JwtService(SECRET, 60, clockFixo);
        String tokenOriginal = jwtService.gerarToken(new AuthenticatedConta(1L, "usuario@madr.com"));

        String[] partes = tokenOriginal.split("\\.");
        String payloadFalsificado = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"admin@madr.com\",\"contaId\":999}".getBytes(StandardCharsets.UTF_8));
        String tokenAdulterado = partes[0] + "." + payloadFalsificado + "." + partes[2];

        assertThatThrownBy(() -> jwtService.validarEExtrairConta(tokenAdulterado))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    @DisplayName("Deve rejeitar token assinado com outra chave secreta")
    void deveRejeitarTokenAssinadoComOutraChaveSecreta() {
        Clock clockFixo = Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC);
        JwtService emissorExterno = new JwtService(OUTRA_SECRET, 60, clockFixo);
        JwtService validadorLocal = new JwtService(SECRET, 60, clockFixo);

        String tokenExterno = emissorExterno.gerarToken(new AuthenticatedConta(1L, "invasor@madr.com"));

        assertThatThrownBy(() -> validadorLocal.validarEExtrairConta(tokenExterno))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    @DisplayName("Deve rejeitar token malformado ou em branco")
    void deveRejeitarTokenMalformadoOuEmBranco() {
        JwtService jwtService = new JwtService(SECRET, 60, Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC));

        assertThatThrownBy(() -> jwtService.validarEExtrairConta("nao-e-um-jwt"))
                .isInstanceOf(MalformedJwtException.class);

        assertThatThrownBy(() -> jwtService.validarEExtrairConta("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
