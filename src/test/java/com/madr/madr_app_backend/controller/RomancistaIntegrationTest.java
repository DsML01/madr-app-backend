package com.madr.madr_app_backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.madr.madr_app_backend.PostgresTestBase;
import com.madr.madr_app_backend.repository.LivroRepository;
import com.madr.madr_app_backend.repository.RomancistaRepository;
import com.madr.madr_app_backend.security.AuthenticatedConta;
import com.madr.madr_app_backend.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.Random.class)
class RomancistaIntegrationTest extends PostgresTestBase {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LivroRepository livroRepository;

    @Autowired
    private RomancistaRepository romancistaRepository;

    @Autowired
    private JwtService jwtService;

    @AfterEach
    void limparBanco() {
        livroRepository.deleteAllInBatch();
        romancistaRepository.deleteAllInBatch();
    }

    private String bearerToken() {
        return "Bearer " + jwtService.gerarToken(new AuthenticatedConta(1L, "leitor@madr.com"));
    }

    @Test
    @DisplayName("POST /romancista - Deve cadastrar e depois retornar 409 ao repetir nome com outra caixa e espaços")
    void deveRetornar409AoCadastrarDuplicadoComOutraCaixaEEspacos() throws Exception {
        MvcResult criado = mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Machado de Assis"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("machado de assis"))
                .andReturn();

        Long id = extractId(criado);

        mockMvc.perform(get("/romancista/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  MACHADO   de  ASSIS?  "}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de dados"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /romancista - Deve validar tamanho após sanitização e devolver array ordenado em invalidFields")
    void deveValidarTamanhoAposSanitizacaoEOrdenarErros() throws Exception {
        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  a  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.nome.length()").value(1))
                .andExpect(jsonPath("$.invalidFields.nome[0]").value("O nome deve ter entre 2 e 100 caracteres"));

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.nome.length()").value(2))
                .andExpect(jsonPath("$.invalidFields.nome[0]").value("O nome deve ter entre 2 e 100 caracteres"))
                .andExpect(jsonPath("$.invalidFields.nome[1]").value("O nome é obrigatório"));
    }

    @Test
    @DisplayName("Fluxo completo: criar -> buscar por id -> listar com filtro -> atualizar -> excluir -> confirmar 404")
    void deveExecutarCicloCompletoSemMocks() throws Exception {
        MvcResult criado = mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  Clarice Lispector  "}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Long id = extractId(criado);

        mockMvc.perform(get("/romancista/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("clarice lispector"));

        mockMvc.perform(get("/romancista").param("nome", "  CLARICE "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("clarice lispector"));

        mockMvc.perform(patch("/romancista/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Clarice Atualizada"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("clarice atualizada"));

        mockMvc.perform(delete("/romancista/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/romancista/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PATCH /romancista/{id} - Deve retornar 409 ao tentar atualizar para nome já usado por outro romancista")
    void deveRetornar409NoPatchParaNomeDeOutroRomancista() throws Exception {
        MvcResult primeiro = mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Machado de Assis"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult segundo = mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Jorge Amado"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Long id1 = extractId(primeiro);
        Long id2 = extractId(segundo);

        mockMvc.perform(patch("/romancista/{id}", id2)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  MACHADO DE ASSIS  "}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/romancista"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(id1))
                .andExpect(jsonPath("$[1].id").value(id2));
    }

    @Test
    @DisplayName("PATCH /romancista/{id} - Deve retornar 200 ao atualizar romancista para o próprio nome com outra caixa e espaços")
    void devePermitirAtualizarParaOMesmoNomeComOutraCaixaEEspacos() throws Exception {
        MvcResult criado = mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Machado de Assis"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        Long id = extractId(criado);

        mockMvc.perform(patch("/romancista/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  MACHADO   de  ASSIS?  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nome").value("machado de assis"));
    }

    private Long extractId(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}
