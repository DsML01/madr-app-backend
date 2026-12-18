package com.madr.madr_app_backend.dto;

import com.madr.madr_app_backend.domain.StringSanitizer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RomancistaRequest(
    @NotBlank(message = "O nome é obrigatório")
    @Size(min = 2, max = 100, message = "O nome deve ter entre 2 e 100 caracteres")
    String nome
) {
    public RomancistaRequest {
        nome = StringSanitizer.sanitize(nome);
    }
}

