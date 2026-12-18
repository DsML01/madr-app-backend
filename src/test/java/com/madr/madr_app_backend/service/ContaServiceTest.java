package com.madr.madr_app_backend.service;

import com.madr.madr_app_backend.dto.ContaRequest;
import com.madr.madr_app_backend.dto.ContaResponse;
import com.madr.madr_app_backend.exception.ContaConflictException;
import com.madr.madr_app_backend.mapper.ContaMapper;
import com.madr.madr_app_backend.model.Conta;
import com.madr.madr_app_backend.repository.ContaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContaServiceTest {

    @Mock
    private ContaRepository repository;

    private final ContaMapper mapper = Mappers.getMapper(ContaMapper.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private ContaService service;

    @BeforeEach
    void setUp() {
        service = new ContaService(repository, mapper, passwordEncoder);
    }

    @Test
    @DisplayName("Deve criar conta sanitizando username, normalizando e-mail e salvando senha em hash BCrypt")
    void deveCriarContaSanitizandoUsernameNormalizandoEmailEHasheandoSenhaComBCrypt() {
        when(repository.existsByUsername("machado de assis")).thenReturn(false);
        when(repository.existsByEmail("machado@madr.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Conta.class))).thenAnswer(invocation -> {
            Conta salva = invocation.getArgument(0);
            salva.setId(1L);
            return salva;
        });

        ContaResponse response = service.criar(new ContaRequest(
                "  Machado   de  Assis? ",
                "  Machado@MADR.com  ",
                "SegredoForte123!"
        ));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.username()).isEqualTo("machado de assis");
        assertThat(response.email()).isEqualTo("machado@madr.com");

        ArgumentCaptor<Conta> captor = ArgumentCaptor.forClass(Conta.class);
        verify(repository).saveAndFlush(captor.capture());
        Conta persistida = captor.getValue();
        assertThat(persistida.getSenha()).isNotEqualTo("SegredoForte123!");
        assertThat(persistida.getSenha()).startsWith("$2a$");
        assertThat(passwordEncoder.matches("SegredoForte123!", persistida.getSenha())).isTrue();
    }

    @Test
    @DisplayName("Deve lançar ContaConflictException quando username ou e-mail já existir")
    void deveLancarConflitoQuandoUsernameOuEmailJaExistir() {
        when(repository.existsByUsername("clarice lispector")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(new ContaRequest("Clarice Lispector", "clarice@madr.com", "123456")))
                .isInstanceOf(ContaConflictException.class);

        when(repository.existsByUsername("jorge amado")).thenReturn(false);
        when(repository.existsByEmail("clarice@madr.com")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(new ContaRequest("Jorge Amado", "CLARICE@madr.com", "123456")))
                .isInstanceOf(ContaConflictException.class);
    }

    @Test
    @DisplayName("Deve traduzir DataIntegrityViolationException para ContaConflictException em corrida ao criar e atualizar")
    void deveTraduzirViolacaoDeUnicidadeParaContaConflictNaCorrida() {
        when(repository.existsByUsername("machado de assis")).thenReturn(false);
        when(repository.existsByEmail("machado@madr.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Conta.class)))
                .thenThrow(new DataIntegrityViolationException("uk_conta_email"));

        assertThatThrownBy(() -> service.criar(new ContaRequest("Machado de Assis", "machado@madr.com", "123456")))
                .isInstanceOf(ContaConflictException.class);

        Conta existente = new Conta();
        existente.setId(1L);
        existente.setUsername("antigo");
        existente.setEmail("antigo@madr.com");
        existente.setSenha("$2a$10$hash");

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        when(repository.existsByUsernameAndIdNot("machado de assis", 1L)).thenReturn(false);
        when(repository.existsByEmailAndIdNot("machado@madr.com", 1L)).thenReturn(false);
        when(repository.saveAndFlush(any(Conta.class)))
                .thenThrow(new DataIntegrityViolationException("uk_conta_username"));

        assertThatThrownBy(() -> service.atualizar(
                1L,
                new ContaRequest("Machado de Assis", "machado@madr.com", "novaSenha"),
                1L
        )).isInstanceOf(ContaConflictException.class);
    }

    @Test
    @DisplayName("Deve propagar DataIntegrityViolationException quando a violação não for uk_conta_username nem uk_conta_email")
    void devePropagarViolacaoDeIntegridadeForaDasConstraintsUnicasDeConta() {
        when(repository.existsByUsername("machado de assis")).thenReturn(false);
        when(repository.existsByEmail("machado@madr.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Conta.class)))
                .thenThrow(new DataIntegrityViolationException("ck_outra_restricao"));

        assertThatThrownBy(() -> service.criar(new ContaRequest("Machado de Assis", "machado@madr.com", "123456")))
                .isInstanceOf(DataIntegrityViolationException.class);

        Conta existente = new Conta();
        existente.setId(1L);
        existente.setUsername("antigo");
        existente.setEmail("antigo@madr.com");
        existente.setSenha("$2a$10$hash");

        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        when(repository.existsByUsernameAndIdNot("machado de assis", 1L)).thenReturn(false);
        when(repository.existsByEmailAndIdNot("machado@madr.com", 1L)).thenReturn(false);

        assertThatThrownBy(() -> service.atualizar(
                1L,
                new ContaRequest("Machado de Assis", "machado@madr.com", "123456"),
                1L
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Deve lançar AccessDeniedException ao tentar atualizar ou excluir conta de outra pessoa")
    void deveLancarAccessDeniedAoTentarAlterarOuExcluirContaDeOutraPessoa() {
        ContaRequest request = new ContaRequest("Invasor", "invasor@madr.com", "123456");

        assertThatThrownBy(() -> service.atualizar(2L, request, 1L))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> service.excluir(2L, 1L))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(repository);
    }
}
