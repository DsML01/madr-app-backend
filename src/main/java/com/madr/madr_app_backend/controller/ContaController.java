package com.madr.madr_app_backend.controller;

import com.madr.madr_app_backend.dto.ContaRequest;
import com.madr.madr_app_backend.dto.ContaResponse;
import com.madr.madr_app_backend.security.AuthenticatedConta;
import com.madr.madr_app_backend.service.ContaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.Servlet;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.apache.coyote.Response;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/conta")
@Tag(name = "Contas", description = "Endpoints para gerenciamento de contas de usuário")

public class ContaController
{
    private final ContaService service;
    public ContaController(ContaService service)
    {
        this.service = service;
    }

    @Operation(summary = "Cadastra uma nova conta")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Conta cadastrada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos"),
            @ApiResponse(responseCode = "409", description = "Username ou e-mail já cadastrado")
    })
    @PostMapping
    public ResponseEntity<ContaResponse> criar(@RequestBody @Valid ContaRequest request)
    {
        ContaResponse criada = service.criar(request);

        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(criada.id())
                .toUri();

        return ResponseEntity.created(location).body(criada);
    }

    @Operation(summary = "Atualiza os dados da própria conta")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conta atualizada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos"),
            @ApiResponse(responseCode = "401", description = "Não autenticado"),
            @ApiResponse(responseCode = "403", description = "Sem permissão para alterar outra conta"),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada"),
            @ApiResponse(responseCode = "409", description = "Username ou e-mail já em uso")
    })
    @PutMapping("/{id}")
    public ResponseEntity<ContaResponse> atualizar(
            @PathVariable @Positive(message = "O id deve ser positivo") Long id,
            @RequestBody @Valid ContaRequest request,
            @AuthenticationPrincipal AuthenticatedConta contaAutenticada)
    {
        return ResponseEntity.ok(service.atualizar(id, request, contaAutenticada.id()));
    }

    @Operation(summary = "Exclui a própria conta")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Conta excluída com sucesso"),
            @ApiResponse(responseCode = "400", description = "ID inválido"),
            @ApiResponse(responseCode = "401", description = "Não autenticado"),
            @ApiResponse(responseCode = "403", description = "Sem permissão para excluir outra conta"),
            @ApiResponse(responseCode = "404", description = "Conta não encontrada")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @PathVariable @Positive(message = "O id deve ser positivo") Long id,
            @AuthenticationPrincipal AuthenticatedConta contaAutenticada)
    {
        service.excluir(id, contaAutenticada.id());
        return ResponseEntity.noContent().build();
    }
}
