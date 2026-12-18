package com.madr.madr_app_backend.repository;

import com.madr.madr_app_backend.PostgresTestBase;
import com.madr.madr_app_backend.model.Livro;
import com.madr.madr_app_backend.model.Romancista;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LivroRepositoryTest extends PostgresTestBase {

    @Autowired
    private LivroRepository livroRepository;

    @Autowired
    private RomancistaRepository romancistaRepository;

    @Test
    @DisplayName("Deve salvar livro associado a romancista e verificar existência por título")
    void deveSalvarEVerificarExistenciaPorTitulo() {
        Romancista romancista = romancistaRepository.saveAndFlush(new Romancista(null, "machado de assis"));
        Livro livro = livroRepository.saveAndFlush(new Livro(null, "dom casmurro", 1899, romancista));

        assertThat(livro.getId()).isNotNull();
        assertThat(livroRepository.existsByTitulo("dom casmurro")).isTrue();
        assertThat(livroRepository.existsByTituloAndIdNot("dom casmurro", livro.getId())).isFalse();
        assertThat(livroRepository.existsByTituloAndIdNot("dom casmurro", livro.getId() + 1)).isTrue();
    }

    @Test
    @DisplayName("Deve barrar a gravação de um segundo livro com o mesmo título pela restrição única do banco")
    void deveBarrarTituloDuplicadoNoBanco() {
        Romancista primeiroAutor = romancistaRepository.saveAndFlush(new Romancista(null, "machado de assis"));
        Romancista segundoAutor = romancistaRepository.saveAndFlush(new Romancista(null, "outro autor"));

        livroRepository.saveAndFlush(new Livro(null, "dom casmurro", 1899, primeiroAutor));

        assertThatThrownBy(() -> livroRepository.saveAndFlush(new Livro(null, "dom casmurro", 1900, segundoAutor)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Deve paginar corretamente quando houver mais livros do que cabem em uma página")
    void devePaginarLivrosEmMultiplasPaginas() {
        Romancista romancista = romancistaRepository.saveAndFlush(new Romancista(null, "autores brasileiros"));
        List<String> titulos = List.of(
                "a moreninha",
                "dom casmurro",
                "iracema",
                "memórias póstumas de brás cubas",
                "o cortiço"
        );
        for (int i = 0; i < titulos.size(); i++) {
            livroRepository.saveAndFlush(new Livro(null, titulos.get(i), 1844 + i, romancista));
        }

        Page<Livro> pagina0 = livroRepository.findAll(PageRequest.of(0, 2, Sort.by("id")));
        Page<Livro> pagina1 = livroRepository.findAll(PageRequest.of(1, 2, Sort.by("id")));
        Page<Livro> pagina2 = livroRepository.findAll(PageRequest.of(2, 2, Sort.by("id")));

        assertPagina(pagina0, 0, true, false, "a moreninha", "dom casmurro");
        assertPagina(pagina1, 1, true, true, "iracema", "memórias póstumas de brás cubas");
        assertPagina(pagina2, 2, false, true, "o cortiço");
    }

    private void assertPagina(
            Page<Livro> pagina,
            int numeroEsperado,
            boolean temProxima,
            boolean temAnterior,
            String... titulosEsperados
    ) {
        assertThat(pagina.getTotalElements()).isEqualTo(5);
        assertThat(pagina.getTotalPages()).isEqualTo(3);
        assertThat(pagina.getNumber()).isEqualTo(numeroEsperado);
        assertThat(pagina.hasNext()).isEqualTo(temProxima);
        assertThat(pagina.hasPrevious()).isEqualTo(temAnterior);
        assertThat(pagina.getContent()).extracting(Livro::getTitulo)
                .containsExactly(titulosEsperados);
    }
}
