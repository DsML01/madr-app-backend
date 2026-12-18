package com.madr.madr_app_backend.service;

import com.madr.madr_app_backend.dto.RomancistaRequest;
import com.madr.madr_app_backend.dto.RomancistaResponse;
import com.madr.madr_app_backend.exception.RomancistaConflictException;
import com.madr.madr_app_backend.exception.RomancistaNotFoundException;
import com.madr.madr_app_backend.mapper.RomancistaMapper;
import com.madr.madr_app_backend.model.Romancista;
import com.madr.madr_app_backend.repository.RomancistaRepository;
import com.madr.madr_app_backend.util.ConstraintViolationChecker;
import com.madr.madr_app_backend.domain.StringSanitizer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RomancistaService {

    private final RomancistaRepository repository;
    private final RomancistaMapper mapper;

    public RomancistaService(RomancistaRepository repository, RomancistaMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional
    public RomancistaResponse criar(RomancistaRequest request) {
        if (repository.existsByNome(request.nome())) {
            throw new RomancistaConflictException(request.nome());
        }

        Romancista romancista = mapper.toEntity(request);
        try {
            Romancista salvo = repository.saveAndFlush(romancista);
            return mapper.toResponse(salvo);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolationChecker.isConstraintViolation(ex, "uk_romancista_nome")) {
                throw new RomancistaConflictException(request.nome());
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public RomancistaResponse buscarPorId(Long id) {
        Romancista romancista = repository.findById(id)
                .orElseThrow(() -> new RomancistaNotFoundException(id));
        return mapper.toResponse(romancista);
    }

    @Transactional(readOnly = true)
    public List<RomancistaResponse> listar(String nomeFiltro) {
        if (nomeFiltro == null || nomeFiltro.isBlank()) {
            return repository.findAll(Sort.by("id")).stream()
                    .map(mapper::toResponse)
                    .toList();
        }
        String filtroSanitizado = StringSanitizer.sanitize(nomeFiltro);
        return repository.findByNomeContainingIgnoreCase(filtroSanitizado, Pageable.unpaged(Sort.by("id")))
                .map(mapper::toResponse)
                .getContent();
    }

    @Transactional
    public RomancistaResponse atualizar(Long id, RomancistaRequest request) {
        Romancista existente = repository.findById(id)
                .orElseThrow(() -> new RomancistaNotFoundException(id));

        String novoNomeSanitizado = StringSanitizer.sanitize(request.nome());

        if (repository.existsByNomeAndIdNot(novoNomeSanitizado, id)) {
            throw new RomancistaConflictException(novoNomeSanitizado);
        }

        existente.setNome(novoNomeSanitizado);
        try {
            Romancista salvo = repository.saveAndFlush(existente);
            return mapper.toResponse(salvo);
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolationChecker.isConstraintViolation(ex, "uk_romancista_nome")) {
                throw new RomancistaConflictException(novoNomeSanitizado);
            }
            throw ex;
        }
    }

    @Transactional
    public void excluir(Long id) {
        if (!repository.existsById(id)) {
            throw new RomancistaNotFoundException(id);
        }
        repository.deleteById(id);
    }
}
