package com.madr.madr_app_backend.exception;

public class LivroConflictException extends RuntimeException {
    public LivroConflictException(String titulo) {
        super("Livro já consta no MADR");
    }
}
