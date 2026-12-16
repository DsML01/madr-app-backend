package com.madr.madr_app_backend.exception;

public class RomancistaConflictException extends RuntimeException {

    public RomancistaConflictException(String nome)
    {
        super("Romancista já consta no MADR");
    }
}
