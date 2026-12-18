package com.madr.madr_app_backend.exception;

public class ContaNotFoundException extends RuntimeException {
    public ContaNotFoundException(Long id) {
        super("Conta não consta no MADR");
    }
}
