package com.madr.madr_app_backend.repository;

import com.madr.madr_app_backend.PostgresTestBase;
import com.madr.madr_app_backend.model.Conta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ContaRepositoryTest extends PostgresTestBase {

    @Autowired
    private ContaRepository contaRepository;

    @Test
    @DisplayName("Deve salvar conta, buscar por e-mail e barrar username duplicado pela constraint única do banco")
    void deveBarrarUsernameDuplicadoNoBanco() {
        Conta primeira = novaConta("machado de assis", "machado@madr.com", "$2a$10$hash1");
        Conta salva = contaRepository.saveAndFlush(primeira);

        assertThat(salva.getId()).isNotNull();
        assertThat(contaRepository.findByEmail("machado@madr.com")).isPresent();

        Conta mesmoUsername = novaConta("machado de assis", "outro@madr.com", "$2a$10$hash2");
        assertThatThrownBy(() -> contaRepository.saveAndFlush(mesmoUsername))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Deve barrar a gravação de uma segunda conta com o mesmo e-mail pela constraint única do banco")
    void deveBarrarEmailDuplicadoNoBanco() {
        contaRepository.saveAndFlush(novaConta("clarice lispector", "clarice@madr.com", "$2a$10$hash1"));

        Conta mesmoEmail = novaConta("outra pessoa", "clarice@madr.com", "$2a$10$hash2");
        assertThatThrownBy(() -> contaRepository.saveAndFlush(mesmoEmail))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Conta novaConta(String username, String email, String senhaHash) {
        Conta conta = new Conta();
        conta.setUsername(username);
        conta.setEmail(email);
        conta.setSenha(senhaHash);
        return conta;
    }
}
