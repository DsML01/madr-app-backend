package com.madr.madr_app_backend.service;

import com.madr.madr_app_backend.dto.TokenRequest;
import com.madr.madr_app_backend.dto.TokenResponse;
import com.madr.madr_app_backend.model.Conta;
import com.madr.madr_app_backend.repository.ContaRepository;
import com.madr.madr_app_backend.security.AuthenticatedConta;
import com.madr.madr_app_backend.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final ContaRepository contaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            ContaRepository contaRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    )
    {
        this.contaRepository = contaRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }
        public TokenResponse autenticar(TokenRequest request)
        {
            String email = request.email().trim().toLowerCase();

            Conta conta = contaRepository.findByEmail(email).orElseThrow(() -> new BadCredentialsException("E-mail ou senha inválidos"));

            if (!passwordEncoder.matches(request.senha(), conta.getSenha()))
            {
                throw new BadCredentialsException("E-mail ou senha inválidos");
            }
            String token = jwtService.gerarToken(new AuthenticatedConta(conta.getId(), conta.getEmail()));

            return new TokenResponse(token, "Bearer");
        }

    public TokenResponse renovarToken(AuthenticatedConta contaAutenticada)
    {
        Conta conta = contaRepository.findById(contaAutenticada.id())
                .orElseThrow(() -> new BadCredentialsException("Conta não encontrada"));
        String token = jwtService.gerarToken(new AuthenticatedConta(conta.getId(), conta.getEmail()));
        return new TokenResponse(token, "Bearer");
    }
}
