package com.madr.madr_app_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ContaRequest (
    @NotBlank(message = "O username é obrigatório")
    String username,

    @NotBlank(message = "O e-mail é obrigatório")
    @Email(message = "O e-mail deve ser válido")
    String email,

    @NotBlank(message = "A senha é obrigatória")
    String senha
) {
}
