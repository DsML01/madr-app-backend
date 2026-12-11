package com.madr.madr_app_backend.dto;

public record TokenResponse(
        String accessToken,
        String tokenType
) {
}
