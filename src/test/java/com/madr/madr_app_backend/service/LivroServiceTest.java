package com.madr.madr_app_backend.service;

import com.madr.madr_app_backend.PostgresTestBase;
import com.madr.madr_app_backend.dto.LivroPatchRequest;
import com.madr.madr_app_backend.dto.LivroRequest;
import com.madr.madr_app_backend.dto.LivroResponse;
import com.madr.madr_app_backend.exception.LivroConflictException;
import com.madr.madr_app_backend.mapper.LivroMapper;
import com.madr.madr_app_backend.model.Livro;
import com.madr.madr_app_backend.model.Romancista;
import com.madr.madr_app_backend.repository.LivroRepository;
import com.madr.madr_app_backend.repository.RomancistaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestMethodOrder(MethodOrderer.Random.class)
class LivroServiceTest extends PostgresTestBase {

    @Autowired
    private LivroRepository livroRepository;

    @Autowired
    private RomancistaRepository romancistaRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final LivroMapper livroMapper = Mappers.getMapper(LivroMapper.class);

    private LivroService livroService;

    @BeforeEach
    void setUp() {
        livroService = new LivroService(livroRepository, romancistaRepository, livroMapper);
    }

    @Test
    @DisplayName("Deve filtrar por título parcial sanitizado, por ano, por ambos e sem filtros usando LivroService")
    void deveFiltrarLivrosPorTituloEAnoNoService() {
        Romancista machado = romancistaRepository.saveAndFlush(new Romancista(null, "machado de assis"));
        salvarLivro(machado, "dom casmurro", 1899);
        salvarLivro(machado, "dom casmurro anotado", 1900);
        salvarLivro(machado, "memórias póstumas de brás cubas", 1899);
        salvarLivro(machado, "quincas borba", 1891);

        PageRequest primeiraPagina = PageRequest.of(0, 10, Sort.by("id"));

        Page<LivroResponse> porTitulo = livroService.listar("  CASMURRO?  ", null, primeiraPagina);
        assertThat(porTitulo.getTotalElements()).isEqualTo(2);
        assertThat(porTitulo.getContent()).extracting(LivroResponse::titulo)
                .containsExactly("dom casmurro", "dom casmurro anotado");

        Page<LivroResponse> porAnoComTituloVazio = livroService.listar("   ", 1899, primeiraPagina);
        assertThat(porAnoComTituloVazio.getTotalElements()).isEqualTo(2);
        assertThat(porAnoComTituloVazio.getContent()).extracting(LivroResponse::titulo)
                .containsExactly("dom casmurro", "memórias póstumas de brás cubas");

        Page<LivroResponse> porTituloEAno = livroService.listar("  DOM ", 1899, primeiraPagina);
        assertThat(porTituloEAno.getTotalElements()).isEqualTo(1);
        assertThat(porTituloEAno.getContent().getFirst().titulo()).isEqualTo("dom casmurro");
        assertThat(porTituloEAno.getContent().getFirst().romancistaId()).isEqualTo(machado.getId());

        Page<LivroResponse> semFiltros = livroService.listar(null, null, primeiraPagina);
        assertThat(semFiltros.getTotalElements()).isEqualTo(4);
    }

    @Test
    @DisplayName("Deve paginar os resultados filtrados do LivroService conferindo conteúdo e total de cada página")
    void devePaginarResultadosFiltradosNoService() {
        Romancista autor = romancistaRepository.saveAndFlush(new Romancista(null, "autor contemporâneo"));
        for (int i = 1; i <= 5; i++) {
            salvarLivro(autor, "crônica da casa " + i, 2020);
        }
        salvarLivro(autor, "crônica antiga", 2019);
        salvarLivro(autor, "romance avulso", 2020);

        Page<LivroResponse> pagina0 = livroService.listar("  CRÔNICA! ", 2020, PageRequest.of(0, 2, Sort.by("id")));
        Page<LivroResponse> pagina1 = livroService.listar("  CRÔNICA! ", 2020, PageRequest.of(1, 2, Sort.by("id")));
        Page<LivroResponse> pagina2 = livroService.listar("  CRÔNICA! ", 2020, PageRequest.of(2, 2, Sort.by("id")));

        assertPaginaResponse(pagina0, 0, "crônica da casa 1", "crônica da casa 2");
        assertPaginaResponse(pagina1, 1, "crônica da casa 3", "crônica da casa 4");
        assertPaginaResponse(pagina2, 2, "crônica da casa 5");
    }

    @Test
    @DisplayName("Deve traduzir violação de título único do banco para LivroConflictException em corrida ao criar")
    void deveTraduzirViolacaoDoBancoParaLivroConflictNaCorridaAoCriar() {
        Romancista machado = romancistaRepository.saveAndFlush(new Romancista(null, "machado de assis"));
        salvarLivro(machado, "dom casmurro", 1899);

        LivroService serviceComCorrida = criarServiceSimulandoCorridaNoExists();

        assertThatThrownBy(() -> serviceComCorrida.criar(new LivroRequest("  Dom Casmurro  ", 1900, machado.getId())))
                .isInstanceOf(LivroConflictException.class)
                .hasMessage("Livro já consta no MADR");
    }

    @Test
    @DisplayName("Deve traduzir violação de título único do banco para LivroConflictException em corrida ao atualizar")
    void deveTraduzirViolacaoDoBancoParaLivroConflictNaCorridaAoAtualizar() {
        Romancista machado = romancistaRepository.saveAndFlush(new Romancista(null, "machado de assis"));
        salvarLivro(machado, "dom casmurro", 1899);
        Livro quincas = livroRepository.saveAndFlush(new Livro(null, "quincas borba", 1891, machado));

        LivroService serviceComCorrida = criarServiceSimulandoCorridaNoExists();

        assertThatThrownBy(() -> serviceComCorrida.atualizar(
                quincas.getId(),
                new LivroPatchRequest("  Dom Casmurro  ", null, null)
        ))
                .isInstanceOf(LivroConflictException.class)
                .hasMessage("Livro já consta no MADR");
    }

    @Test
    @DisplayName("Não deve traduzir falha de FK ao criar (romancista excluído entre findById e saveAndFlush) para LivroConflictException")
    void naoDeveTraduzirFalhaDeForeignKeyParaLivroConflictAoCriar() {
        Romancista clarice = romancistaRepository.saveAndFlush(new Romancista(null, "clarice lispector"));
        LivroService serviceComExclusaoConcorrente = criarServiceSimulandoExclusaoConcorrenteDoRomancista();

        assertThatThrownBy(() -> serviceComExclusaoConcorrente.criar(
                new LivroRequest("A Hora da Estrela", 1977, clarice.getId())
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Não deve traduzir falha de FK ao atualizar (romancista excluído entre findById e saveAndFlush) para LivroConflictException")
    void naoDeveTraduzirFalhaDeForeignKeyParaLivroConflictAoAtualizar() {
        Romancista machado = romancistaRepository.saveAndFlush(new Romancista(null, "machado de assis"));
        Romancista jorge = romancistaRepository.saveAndFlush(new Romancista(null, "jorge amado"));
        Livro livroExistente = livroRepository.saveAndFlush(new Livro(null, "dom casmurro", 1899, machado));
        LivroService serviceComExclusaoConcorrente = criarServiceSimulandoExclusaoConcorrenteDoRomancista();

        assertThatThrownBy(() -> serviceComExclusaoConcorrente.atualizar(
                livroExistente.getId(),
                new LivroPatchRequest(null, null, jorge.getId())
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    private LivroService criarServiceSimulandoExclusaoConcorrenteDoRomancista() {
        RomancistaRepository repoComExclusaoAposBusca = (RomancistaRepository) Proxy.newProxyInstance(
                RomancistaRepository.class.getClassLoader(),
                new Class<?>[]{RomancistaRepository.class},
                (proxy, method, args) -> {
                    try {
                        Object resultado = method.invoke(romancistaRepository, args);
                        if ("findById".equals(method.getName())) {
                            jdbcTemplate.update("DELETE FROM \"romancista\" WHERE \"roma_cd_id\" = ?", args[0]);
                        }
                        return resultado;
                    } catch (InvocationTargetException ex) {
                        throw ex.getTargetException();
                    }
                }
        );
        return new LivroService(livroRepository, repoComExclusaoAposBusca, livroMapper);
    }

    private LivroService criarServiceSimulandoCorridaNoExists() {
        LivroRepository repoComCorrida = (LivroRepository) Proxy.newProxyInstance(
                LivroRepository.class.getClassLoader(),
                new Class<?>[]{LivroRepository.class},
                (proxy, method, args) -> {
                    if ("existsByTitulo".equals(method.getName())
                            || "existsByTituloAndIdNot".equals(method.getName())) {
                        return false;
                    }
                    try {
                        return method.invoke(livroRepository, args);
                    } catch (InvocationTargetException ex) {
                        throw ex.getTargetException();
                    }
                }
        );
        return new LivroService(repoComCorrida, romancistaRepository, livroMapper);
    }

    private void assertPaginaResponse(Page<LivroResponse> pagina, int numeroEsperado, String... titulosEsperados) {
        assertThat(pagina.getTotalElements()).isEqualTo(5);
        assertThat(pagina.getTotalPages()).isEqualTo(3);
        assertThat(pagina.getNumber()).isEqualTo(numeroEsperado);
        assertThat(pagina.getContent()).extracting(LivroResponse::titulo)
                .containsExactly(titulosEsperados);
    }

    private void salvarLivro(Romancista romancista, String titulo, int ano) {
        livroRepository.saveAndFlush(new Livro(null, titulo, ano, romancista));
    }
}
