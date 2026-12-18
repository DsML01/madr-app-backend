package com.madr.madr_app_backend.domain;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class StringSanitizer {

    private static final Pattern SEPARADORES_UNICODE = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern CARACTERES_INDESEJADOS = Pattern.compile(
            "(?<![\\p{L}\\p{N}])['-]|['-](?![\\p{L}\\p{N}])|[^\\p{L}\\p{N}\\p{M} '-]"
    );
    private static final Pattern ESPACOS_DUPLICADOS = Pattern.compile("\\s+");

    private StringSanitizer() {}

    public static String sanitize(String input) {
        if (input == null) {
            return null;
        }

        String normalizado = Normalizer.normalize(input, Normalizer.Form.NFC)
                .replace('\u2019', '\'')
                .replace('\u2018', '\'');

        String comEspacosPadronizados = SEPARADORES_UNICODE.matcher(normalizado).replaceAll(" ");
        String limpo = CARACTERES_INDESEJADOS.matcher(comEspacosPadronizados).replaceAll("");

        return ESPACOS_DUPLICADOS.matcher(limpo)
                .replaceAll(" ")
                .strip()
                .toLowerCase(Locale.ROOT);
    }
}
