package io.github.flaxcoder.devnotes.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class HandlesTest {

    @ParameterizedTest
    @ValueSource(strings = {"flavio", "flavio_trettenero", "dev42", "abc", "a23456789012345678901234567890"})
    void handleValidi(String handle) {
        assertTrue(Handles.isValid(handle));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "1flavio", "_flavio", "Flavio", "flavio trettenero", "flavio.t", "flavio-t",
            "a234567890123456789012345678901"})
    void handleNonValidi(String handle) {
        assertFalse(Handles.isValid(handle));
    }

    @ParameterizedTest
    @CsvSource({
            "Flavio Trettenero, flavio_trettenero",
            "Niccolò Rossi,     niccolo_rossi",
            "  Utente  Writer!, utente_writer",
            "Admin,             admin_dev",
            "Support,           support_dev",
            "42,                dev",
            "Ji,                dev"
    })
    void suggerimentoDalNome(String displayName, String expected) {
        assertEquals(expected, Handles.suggestFrom(displayName));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Admin", "User", "Me", "42", "Ji", "!!!"})
    void ilSuggerimentoEMaiRiservatoOInvalido(String displayName) {
        String handle = Handles.suggestFrom(displayName);
        assertTrue(Handles.isValid(handle), handle);
        assertFalse(Handles.isReserved(handle), handle);
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "me", "moderation", "api"})
    void paroleRiservate(String handle) {
        assertTrue(Handles.isReserved(handle));
    }

    @ParameterizedTest
    @CsvSource({"  Flavio_T  , flavio_t", "MARIO, mario"})
    void normalizzazione(String input, String expected) {
        assertEquals(expected, Handles.normalize(input));
    }
}
