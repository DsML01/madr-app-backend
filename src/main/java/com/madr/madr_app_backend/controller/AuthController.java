package com.madr.madr_app_backend.controller;

import com.madr.madr_app_backend.dto.TokenRequest;
import com.madr.madr_app_backend.dto.TokenResponse;
import com.madr.madr_app_backend.security.AuthenticatedConta;
import com.madr.madr_app_backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Autenticação", description = "Endpoints para login e renovação de token JWT")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService)
    {
        this.authService = authService;
    }

    @Operation(summary = "Autentica uma conta e devolve um JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token gerado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "E-mail ou senha inválidos")
    })
    @PostMapping("/token")
    public ResponseEntity<TokenResponse> login(@RequestBody @Valid TokenRequest request)
    {
        return ResponseEntity.ok(authService.autenticar(request));
    }

    @Operation(summary = "Renova o token JWT da conta autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token renovado com sucesso"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado")
    })
    @PostMapping("/refresh-token")
    public ResponseEntity<TokenResponse> refreshToken(
            @AuthenticationPrincipal AuthenticatedConta contaAutenticada)
    {
        return ResponseEntity.ok(authService.renovarToken(contaAutenticada));
    }
}
