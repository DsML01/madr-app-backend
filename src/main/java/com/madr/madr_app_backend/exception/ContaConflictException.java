package com.madr.madr_app_backend.exception;

public class ContaConflictException extends RuntimeException {
    public ContaConflictException() {
        super("Conta já consta no MADR");
    }
}
