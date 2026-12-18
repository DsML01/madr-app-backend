package com.madr.madr_app_backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.madr.madr_app_backend.dto.RomancistaRequest;
import com.madr.madr_app_backend.dto.RomancistaResponse;
import com.madr.madr_app_backend.exception.GlobalExceptionHandler;
import com.madr.madr_app_backend.exception.RomancistaConflictException;
import com.madr.madr_app_backend.exception.RomancistaNotFoundException;
import com.madr.madr_app_backend.security.AuthenticatedConta;
import com.madr.madr_app_backend.security.CustomAccessDeniedHandler;
import com.madr.madr_app_backend.security.CustomAuthenticationEntryPoint;
import com.madr.madr_app_backend.security.JwtAuthenticationFilter;
import com.madr.madr_app_backend.security.JwtService;
import com.madr.madr_app_backend.security.SecurityConfig;
import com.madr.madr_app_backend.service.RomancistaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RomancistaController.class)
@Import({
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        JwtService.class
})
public class RomancistaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private RomancistaService service;

    private String bearerToken() {
        return "Bearer " + jwtService.gerarToken(new AuthenticatedConta(1L, "leitor@madr.com"));
    }

    @Test
    @DisplayName("POST /romancista - Deve retornar 201 Created quando autenticado e payload for válido")
    void deveCriarRomancistaComSucesso() throws Exception {
        RomancistaRequest request = new RomancistaRequest("Machado de Assis");
        RomancistaResponse response = new RomancistaResponse(1L, "machado de assis");
        when(service.criar(any(RomancistaRequest.class))).thenReturn(response);

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/romancista/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("machado de assis"));
    }

    @Test
    @DisplayName("POST /romancista?foo=bar - Deve retornar Location apenas com a URI do recurso criado (sem query params)")
    void deveIgnorarQueryParamsNoHeaderLocationAoCriar() throws Exception {
        RomancistaRequest request = new RomancistaRequest("Machado de Assis");
        RomancistaResponse response = new RomancistaResponse(1L, "machado de assis");
        when(service.criar(any(RomancistaRequest.class))).thenReturn(response);

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .queryParam("foo", "bar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/romancista/1"));
    }

    @Test
    @DisplayName("POST /romancista - Deve retornar 400 Bad Request com lista ordenada de erros quando o nome for inválido")
    void deveRetornar400QuandoNomeForInvalido() throws Exception {
        RomancistaRequest requestInvalido = new RomancistaRequest("");

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestInvalido)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Erro de validação"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.invalidFields.nome").isArray())
                .andExpect(jsonPath("$.invalidFields.nome.length()").value(2))
                .andExpect(jsonPath("$.invalidFields.nome[0]").value("O nome deve ter entre 2 e 100 caracteres"))
                .andExpect(jsonPath("$.invalidFields.nome[1]").value("O nome é obrigatório"));
    }

    @Test
    @DisplayName("POST /romancista - Deve retornar 400 quando o nome sanitizado ficar menor que 2 caracteres")
    void deveRetornar400QuandoNomeSanitizadoForMuitoCurto() throws Exception {
        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  a  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Erro de validação"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.invalidFields.nome").isArray())
                .andExpect(jsonPath("$.invalidFields.nome.length()").value(1))
                .andExpect(jsonPath("$.invalidFields.nome[0]").value("O nome deve ter entre 2 e 100 caracteres"));
    }

    @Test
    @DisplayName("POST /romancista - Deve retornar 400 quando o nome tiver apenas pontuação e ficar vazio após sanitizar")
    void deveRetornar400QuandoNomeTiverApenasPontuacao() throws Exception {
        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "  ???  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Erro de validação"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.invalidFields.nome").exists());
    }

    @Test
    @DisplayName("POST /romancista - Deve retornar 409 Conflict quando o autor já existir")
    void deveRetornar409QuandoNomeDuplicado() throws Exception {
        RomancistaRequest request = new RomancistaRequest("Clarice Lispector");
        when(service.criar(any(RomancistaRequest.class)))
                .thenThrow(new RomancistaConflictException("clarice lispector"));

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de dados"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("GET /romancista/{id} - Deve retornar 200 OK sem exigir token quando o autor existir")
    void deveBuscarPorIdComSucesso() throws Exception {
        when(service.buscarPorId(1L)).thenReturn(new RomancistaResponse(1L, "machado de assis"));

        mockMvc.perform(get("/romancista/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("machado de assis"));
    }

    @Test
    @DisplayName("GET /romancista/{id} - Deve retornar 404 Not Found sem exigir token quando o autor não existir")
    void deveRetornar404QuandoBuscarIdInexistente() throws Exception {
        when(service.buscarPorId(99L)).thenThrow(new RomancistaNotFoundException(99L));

        mockMvc.perform(get("/romancista/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Romancista não encontrado"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("GET /romancista - Deve retornar 200 OK sem exigir token com a lista de autores")
    void deveListarRomancistas() throws Exception {
        when(service.listar(null)).thenReturn(List.of(
                new RomancistaResponse(1L, "machado de assis"),
                new RomancistaResponse(2L, "clarice lispector")
        ));

        mockMvc.perform(get("/romancista"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nome").value("machado de assis"))
                .andExpect(jsonPath("$[1].nome").value("clarice lispector"));
    }

    @Test
    @DisplayName("GET /romancista?nome= - Deve retornar 200 OK sem exigir token com a lista filtrada por nome")
    void deveListarRomancistasFiltrandoPorNome() throws Exception {
        when(service.listar("machado")).thenReturn(List.of(
                new RomancistaResponse(1L, "machado de assis")
        ));

        mockMvc.perform(get("/romancista").param("nome", "machado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("machado de assis"));
    }

    @Test
    @DisplayName("PATCH /romancista/{id} - Deve retornar 200 OK ao atualizar autenticado")
    void deveAtualizarComSucesso() throws Exception {
        RomancistaRequest request = new RomancistaRequest("Machado Atualizado");
        when(service.atualizar(eq(1L), any(RomancistaRequest.class)))
                .thenReturn(new RomancistaResponse(1L, "machado atualizado"));

        mockMvc.perform(patch("/romancista/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("machado atualizado"));
    }

    @Test
    @DisplayName("PATCH /romancista/{id} - Deve retornar 404 Not Found se tentar atualizar id inexistente")
    void deveRetornar404AoAtualizarInexistente() throws Exception {
        RomancistaRequest request = new RomancistaRequest("Autor Qualquer");
        when(service.atualizar(eq(99L), any(RomancistaRequest.class)))
                .thenThrow(new RomancistaNotFoundException(99L));

        mockMvc.perform(patch("/romancista/99")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PATCH /romancista/{id} - Deve retornar 409 Conflict quando o novo nome já estiver em uso")
    void deveRetornar409AoAtualizarComNomeDuplicado() throws Exception {
        RomancistaRequest request = new RomancistaRequest("Clarice Lispector");
        when(service.atualizar(eq(1L), any(RomancistaRequest.class)))
                .thenThrow(new RomancistaConflictException("clarice lispector"));

        mockMvc.perform(patch("/romancista/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de dados"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("DELETE /romancista/{id} - Deve retornar 204 No Content ao excluir autenticado")
    void deveExcluirComSucesso() throws Exception {
        mockMvc.perform(delete("/romancista/1")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /romancista/{id} - Deve retornar 404 Not Found se tentar excluir inexistente")
    void deveRetornar404AoExcluirInexistente() throws Exception {
        doThrow(new RomancistaNotFoundException(99L)).when(service).excluir(99L);

        mockMvc.perform(delete("/romancista/99")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(longs = {-1L, 0L})
    @DisplayName("GET, PATCH e DELETE /romancista/{id} - Deve retornar 400 quando o id na URL não for positivo")
    void deveRetornar400QuandoIdNaUrlNaoForPositivo(long idInvalido) throws Exception {
        RomancistaRequest request = new RomancistaRequest("Machado de Assis");

        mockMvc.perform(get("/romancista/{id}", idInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.id[0]").value("O id deve ser positivo"));

        mockMvc.perform(patch("/romancista/{id}", idInvalido)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.id[0]").value("O id deve ser positivo"));

        mockMvc.perform(delete("/romancista/{id}", idInvalido)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.id[0]").value("O id deve ser positivo"));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("POST, PATCH e DELETE /romancista - Deve retornar 401 com ProblemDetail quando chamado sem token")
    void deveRetornar401ComProblemDetailNasRotasProtegidasSemToken() throws Exception {
        String body = objectMapper.writeValueAsString(new RomancistaRequest("Machado de Assis"));

        mockMvc.perform(post("/romancista")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Não autenticado"));

        mockMvc.perform(patch("/romancista/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(delete("/romancista/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("POST, PATCH e DELETE /romancista - Deve retornar 401 com ProblemDetail quando o token for inválido")
    void deveRetornar401ComProblemDetailNasRotasProtegidasComTokenInvalido() throws Exception {
        String body = objectMapper.writeValueAsString(new RomancistaRequest("Machado de Assis"));
        String tokenInvalido = "Bearer token.invalido.adulterado";

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, tokenInvalido)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Não autenticado"));

        mockMvc.perform(patch("/romancista/1")
                        .header(HttpHeaders.AUTHORIZATION, tokenInvalido)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(delete("/romancista/1")
                        .header(HttpHeaders.AUTHORIZATION, tokenInvalido))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(service);
    }
}
