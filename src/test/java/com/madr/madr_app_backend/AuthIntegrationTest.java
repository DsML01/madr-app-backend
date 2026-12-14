package com.madr.madr_app_backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.madr.madr_app_backend.dto.ContaRequest;
import com.madr.madr_app_backend.dto.RomancistRequest;
import com.madr.madr_app_backend.dto.TokenRequest;
import com.madr.madr_app_backend.model.Conta;
import com.madr.madr_app_backend.repository.ContaRepository;
import com.madr.madr_app_backend.repository.LivroRepository;
import com.madr.madr_app_backend.repository.RomancistaRepository;
import com.madr.madr_app_backend.security.AuthenticatedConta;
import com.madr.madr_app_backend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.Random.class)
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private LivroRepository livroRepository;

    @Autowired
    private RomancistaRepository romancistaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Value("${madr.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void limparBanco() {
        livroRepository.deleteAllInBatch();
        romancistaRepository.deleteAllInBatch();
        contaRepository.deleteAllInBatch();
    }

    @Test
    @DisplayName("Fluxo completo: criar conta -> obter token -> usar rota protegida -> barrar alteração/exclusão de outra conta com 403 ProblemDetail")
    void deveExecutarFluxoCompletoDeAutenticacaoEAutorizacao() throws Exception {
        MvcResult contaAResult = mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "  Machado   de  Assis? ",
                                "  Machado@Madr.com  ",
                                "Senh@123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("machado de assis"))
                .andExpect(jsonPath("$.email").value("machado@madr.com"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andReturn();

        Long idContaA = extrairId(contaAResult);
        Conta contaANoBanco = contaRepository.findById(idContaA).orElseThrow();
        assertThat(contaANoBanco.getSenha()).isNotEqualTo("Senh@123");
        assertThat(passwordEncoder.matches("Senh@123", contaANoBanco.getSenha())).isTrue();

        String tokenContaA = realizarLogin("machado@madr.com", "Senh@123");

        mockMvc.perform(post("/romancista")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RomancistRequest("Clarice Lispector"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Não autenticado"));

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.adulterado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RomancistRequest("Clarice Lispector"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenContaA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RomancistRequest("Clarice Lispector"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("clarice lispector"));

        MvcResult contaBResult = mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Jorge Amado",
                                "jorge@madr.com",
                                "Outr@456"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        Long idContaB = extrairId(contaBResult);

        mockMvc.perform(put("/conta/{id}", idContaB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenContaA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Jorge Invadido",
                                "invadido@madr.com",
                                "Hack123!"
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Acesso negado"))
                .andExpect(jsonPath("$.type").value("https://madr.com/errors/forbidden"));

        mockMvc.perform(delete("/conta/{id}", idContaB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenContaA))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Acesso negado"));

        assertThat(contaRepository.findById(idContaB)).isPresent();
    }

    @Test
    @DisplayName("PUT, POST /refresh-token e DELETE /conta/{id}: dono deve atualizar própria conta, renovar token e excluir própria conta")
    void devePermitirAoDonoAtualizarRenovarTokenEExcluirPropriaConta() throws Exception {
        MvcResult criada = mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Clarice Lispector",
                                "clarice@madr.com",
                                "Init1234"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        Long id = extrairId(criada);
        String tokenInicial = realizarLogin("clarice@madr.com", "Init1234");

        mockMvc.perform(put("/conta/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenInicial)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "  CLARICE   LISPECTOR  ",
                                "clarice.nova@madr.com",
                                "Nova5678"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.username").value("clarice lispector"))
                .andExpect(jsonPath("$.email").value("clarice.nova@madr.com"))
                .andExpect(jsonPath("$.senha").doesNotExist());

        mockMvc.perform(post("/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TokenRequest("clarice.nova@madr.com", "Init1234"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos"));

        MvcResult refreshResult = mockMvc.perform(post("/refresh-token")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenInicial))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        String tokenRenovado = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("accessToken").asText();
        AuthenticatedConta extraida = jwtService.validarEExtrairConta(tokenRenovado);
        assertThat(extraida).isEqualTo(new AuthenticatedConta(id, "clarice.nova@madr.com"));

        mockMvc.perform(delete("/conta/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenRenovado))
                .andExpect(status().isNoContent());

        assertThat(contaRepository.findById(id)).isEmpty();

        mockMvc.perform(post("/refresh-token")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenRenovado))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("POST e PUT /conta: deve retornar 409 ProblemDetail quando username (após sanitizar) ou e-mail já estiver em uso")
    void deveRetornar409EmDuplicidadeDeUsernameOuEmail() throws Exception {
        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Machado de Assis",
                                "machado@madr.com",
                                "123456"
                        ))))
                .andExpect(status().isCreated());

        MvcResult segunda = mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Guimarães Rosa",
                                "rosa@madr.com",
                                "123456"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        Long idRosa = extrairId(segunda);
        String tokenRosa = realizarLogin("rosa@madr.com", "123456");

        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "  MACHADO   DE  ASSIS? ",
                                "outro@madr.com",
                                "123456"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Outro Autor",
                                "  MACHADO@MADR.COM ",
                                "123456"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(put("/conta/{id}", idRosa)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenRosa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "  machado de assis ",
                                "rosa@madr.com",
                                "123456"
                        ))))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/conta/{id}", idRosa)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenRosa)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest(
                                "Guimarães Rosa",
                                "MACHADO@madr.com",
                                "123456"
                        ))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Deve rejeitar token expirado em rotas protegidas e no /refresh-token com 401 ProblemDetail")
    void deveRejeitarTokenExpiradoCom401ProblemDetail() throws Exception {
        JwtService emissorNoPassado = new JwtService(
                jwtSecret,
                60,
                Clock.offset(Clock.systemUTC(), Duration.ofMinutes(-120))
        );
        String tokenExpirado = emissorNoPassado.gerarToken(new AuthenticatedConta(1L, "expirado@madr.com"));

        mockMvc.perform(post("/refresh-token")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Não autenticado"));

        mockMvc.perform(post("/romancista")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RomancistRequest("Autor"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Deve validar payloads inválidos em /conta e /token e IDs não positivos em /conta/{id} com 400 ProblemDetail")
    void deveRetornar400ComProblemDetailParaEntradasInvalidasEmContaEToken() throws Exception {
        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "  ???  ", "email": "invalido", "senha": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalidFields.username").isArray())
                .andExpect(jsonPath("$.invalidFields.email").isArray())
                .andExpect(jsonPath("$.invalidFields.senha").isArray());

        // Senha fora do intervalo 6..8 dígitos -> 400 ProblemDetail
        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "Machado de Assis", "email": "machado@madr.com", "senha": "12345"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalidFields.senha[0]").value("A senha deve ter entre 6 e 8 dígitos"));

        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "Machado de Assis", "email": "machado@madr.com", "senha": "123456789"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalidFields.senha[0]").value("A senha deve ter entre 6 e 8 dígitos"));

        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "  ab  ", "email": "machado@madr.com", "senha": "123456"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalidFields.username[0]").value("O username deve ter entre 3 e 30 caracteres"));

        mockMvc.perform(post("/conta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "1234567890123456789012345678901", "email": "machado@madr.com", "senha": "123456"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.invalidFields.username[0]").value("O username deve ter entre 3 e 30 caracteres"));

        mockMvc.perform(post("/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TokenRequest("inexistente@madr.com", "123456"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos"));

        String tokenValido = jwtService.gerarToken(new AuthenticatedConta(1L, "teste@madr.com"));

        mockMvc.perform(put("/conta/-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenValido)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ContaRequest("Autor", "autor@madr.com", "123456"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.id[0]").value("O id deve ser positivo"));

        mockMvc.perform(delete("/conta/0")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenValido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.id[0]").value("O id deve ser positivo"));
    }

    private String realizarLogin(String email, String senha) throws Exception {
        MvcResult tokenResult = mockMvc.perform(post("/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TokenRequest(email, senha))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(tokenResult.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private Long extrairId(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}
