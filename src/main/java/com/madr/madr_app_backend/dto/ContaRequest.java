package com.madr.madr_app_backend.dto;

import com.madr.madr_app_backend.util.StringSanitizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record ContaRequest(
        @NotBlank(message = "O username é obrigatório")
        @Size(min = 2, max = 255, message = "O username deve ter entre 2 e 255 caracteres")
        String username,

        @NotBlank(message = "O e-mail é obrigatório")
        @Email(message = "O e-mail deve ser válido")
        @Size(max = 255, message = "O e-mail deve ter no máximo 255 caracteres")
        String email,

        @NotBlank(message = "A senha é obrigatória")
        @Size(min = 6, max = 8, message = "A senha deve ter entre 6 e 8 dígitos")
        String senha
) {
    public ContaRequest {
        username = StringSanitizer.sanitize(username);
        email = email != null ? email.trim().toLowerCase(Locale.ROOT) : null;
    }
}
