package com.madr.madr_app_backend.util;

import org.springframework.dao.DataIntegrityViolationException;

import java.util.Locale;

public final class ConstraintViolationChecker {

    private ConstraintViolationChecker() {
    }

    public static boolean isConstraintViolation(DataIntegrityViolationException ex, String constraintName) {
        String causa = ex.getMostSpecificCause().getMessage();
        return causa != null && causa.toLowerCase(Locale.ROOT).contains(constraintName.toLowerCase(Locale.ROOT));
    }
}
