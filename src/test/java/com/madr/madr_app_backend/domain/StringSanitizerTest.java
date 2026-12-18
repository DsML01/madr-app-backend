package com.madr.madr_app_backend.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

public class StringSanitizerTest {

    @ParameterizedTest(name = "Entrada: \"{0}\" -> Saída esperada: \"{1}\"")
    @CsvSource(quoteCharacter = '"', textBlock = """
            "Machado de Assis",                        "machado de assis"
            "Manuel        Bandeira",                  "manuel bandeira"
            "Edgar Alan Poe         ",                 "edgar alan poe"
            "Androides Sonham Com Ovelhas Elétricas?", "androides sonham com ovelhas elétricas"
            "  breve  história  do tempo ",            "breve história do tempo"
            "O mundo assombrado pelos demônios",       "o mundo assombrado pelos demônios"
            "Manuel\u00A0\u00A0Bandeira",              "manuel bandeira"
            "\u00A0Manuel\u00A0Bandeira\u00A0",        "manuel bandeira"
            "Jose\u0301 Saramago",                     "jos\u00E9 saramago"
            "Jean-Paul Sartre",                        "jean-paul sartre"
            "Flannery O'Connor",                       "flannery o'connor"
            "Flannery O\u2019Connor",                  "flannery o'connor"
            "  ---  ",                                 ""
            """)
    @DisplayName("Deve sanitizar strings conforme o enunciado, NBSP, NFC/NFD e pontuação em nomes")
    void deveSanitiarNomesCorretamente(String entrada, String esperado) {
        String resultado = StringSanitizer.sanitize(entrada);
        assertThat(resultado).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Deve retornar nulo se a entrada for nula")
    void deveRetornarNullQuandoEntradaForNull() {
        assertThat(StringSanitizer.sanitize(null)).isNull();
    }

}
