package com.madr.madr_app_backend.service;

import com.madr.madr_app_backend.domain.StringSanitizer;
import com.madr.madr_app_backend.dto.ContaRequest;
import com.madr.madr_app_backend.dto.ContaResponse;
import com.madr.madr_app_backend.exception.ContaConflictException;
import com.madr.madr_app_backend.exception.ContaNotFoundException;
import com.madr.madr_app_backend.mapper.ContaMapper;
import com.madr.madr_app_backend.model.Conta;
import com.madr.madr_app_backend.repository.ContaRepository;
import com.madr.madr_app_backend.util.ConstraintViolationChecker;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class ContaService {
    private final ContaRepository repository;
    private final ContaMapper mapper;
    private final PasswordEncoder passwordEncoder;

    public ContaService(ContaRepository repository, ContaMapper mapper, PasswordEncoder passwordEncoder)
    {
        this.repository = repository;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public ContaResponse criar(ContaRequest request)
    {
        String username = StringSanitizer.sanitize(request.username());
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (repository.existsByUsername(username))
        {
            throw new ContaConflictException();
        }
        if (repository.existsByEmail(email)) {
            throw new ContaConflictException();
        }

        Conta conta = new Conta();
        conta.setUsername(username);
        conta.setEmail(email);
        conta.setSenha(passwordEncoder.encode(request.senha()));

        try {
            return mapper.toResponse(repository.saveAndFlush(conta));
        } catch (DataIntegrityViolationException ex) {
            if (isUniqueContaViolation(ex)) {
                throw new ContaConflictException();
            }
            throw ex;
        }
    }

    @Transactional
    public ContaResponse atualizar(Long id, ContaRequest request, Long contaAutenticadaId)
    {
        if (!id.equals(contaAutenticadaId)) {
            throw new AccessDeniedException("Você não tem permissão para alterar outra conta");
        }

        Conta conta = repository.findById(id).orElseThrow(() -> new ContaNotFoundException(id));
        String username = StringSanitizer.sanitize(request.username());
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (repository.existsByUsernameAndIdNot(username, id))
        {
            throw new ContaConflictException();
        }

        if (repository.existsByEmailAndIdNot(email, id))
        {
            throw new ContaConflictException();
        }

        conta.setUsername(username);
        conta.setEmail(email);
        conta.setSenha(passwordEncoder.encode(request.senha()));

        try {
            return mapper.toResponse(repository.saveAndFlush(conta));
        } catch (DataIntegrityViolationException ex) {
            if (isUniqueContaViolation(ex)) {
                throw new ContaConflictException();
            }
            throw ex;
        }
    }

    private boolean isUniqueContaViolation(DataIntegrityViolationException ex)
    {
        return ConstraintViolationChecker.isConstraintViolation(ex, "uk_conta_username")
                || ConstraintViolationChecker.isConstraintViolation(ex, "uk_conta_email");
    }

    @Transactional
    public void excluir(Long id, Long contaAutenticadaId)
    {
        if (!id.equals(contaAutenticadaId))
        {
            throw new AccessDeniedException("Você não tem permissão para excluir outra conta");
        }

        Conta conta = repository.findById(id).orElseThrow(() -> new ContaNotFoundException(id));
        repository.delete(conta);
    }
}
