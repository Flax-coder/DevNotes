package io.github.flaxcoder.devnotes.dtos.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.github.flaxcoder.devnotes.dtos.api.RegisterRequest;
import io.github.flaxcoder.devnotes.dtos.api.ResetPasswordRequest;
import io.github.flaxcoder.devnotes.dtos.api.UpdateMeRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class ValidPasswordTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll static void init() { factory = Validation.buildDefaultValidatorFactory(); validator = factory.getValidator(); }
    @AfterAll static void close() { factory.close(); }

    private static List<String> passwordErrors(Object dto) {
        return validator.validate(dto).stream()
                .filter(v -> v.getPropertyPath().toString().equals("password"))
                .map(ConstraintViolation::getMessage).sorted().toList();
    }

    private static RegisterRequest register(String password) {
        RegisterRequest r = new RegisterRequest();
        r.setUsername("Mario"); r.setEmail("mario@devnotes.it"); r.setPassword(password);
        return r;
    }

    @Test
    void registrazioneRifiutaPasswordCorte() {
        assertEquals(List.of("La password deve avere almeno 8 caratteri"), passwordErrors(register("a")));
        assertEquals(List.of("La password deve avere almeno 8 caratteri"), passwordErrors(register("1234567")));
        assertTrue(passwordErrors(register("12345678")).isEmpty());
    }

    @Test
    void limiteDi72Byte() {
        assertTrue(passwordErrors(register("a".repeat(72))).isEmpty());
        assertEquals(List.of("La password è troppo lunga (al massimo 72 caratteri)"), passwordErrors(register("a".repeat(73))));
        // 36 lettere accentate = 72 byte in UTF-8: ok; 37 no
        assertTrue(passwordErrors(register("è".repeat(36))).isEmpty());
        assertEquals(1, passwordErrors(register("è".repeat(37))).size());
    }

    @Test
    void emojiContanoComeUnCarattere() {
        // 7 emoji = 7 caratteri (anche se 14 unità UTF-16): troppo corta
        assertEquals(1, passwordErrors(register("😀".repeat(7))).size());
        assertTrue(passwordErrors(register("😀".repeat(8))).isEmpty());   // 32 byte
    }

    @Test
    void registrazioneSenzaPassword() {
        assertEquals(List.of("Scegli una password"), passwordErrors(register("")));
    }

    @Test
    void profiloPasswordFacoltativa() {
        UpdateMeRequest u = new UpdateMeRequest();
        u.username = "Mario"; u.email = "mario@devnotes.it";
        assertTrue(passwordErrors(u).isEmpty());
        u.password = "corta";
        assertEquals(List.of("La nuova password deve avere almeno 8 caratteri"), passwordErrors(u));
        u.password = "a".repeat(73);
        assertEquals(List.of("La password è troppo lunga (al massimo 72 caratteri)"), passwordErrors(u));
    }

    @Test
    void resetStesseRegole() {
        assertEquals(List.of("La password deve avere almeno 8 caratteri"), passwordErrors(new ResetPasswordRequest("t", "corta")));
        assertEquals(1, passwordErrors(new ResetPasswordRequest("t", "a".repeat(73))).size());
        assertTrue(passwordErrors(new ResetPasswordRequest("t", "nuova-password")).isEmpty());
    }
}
