package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import io.github.flaxcoder.devnotes.services.ContentLimits.Action;

class ContentLimitsTest {

    private AttemptLimiterTest.MutableClock clock;
    private ContentLimits limits;

    @BeforeEach
    void setUp() {
        clock = new AttemptLimiterTest.MutableClock();
        limits = new ContentLimits(clock);
    }

    private static UsernamePasswordAuthenticationToken user(String email, String... roles) {
        return new UsernamePasswordAuthenticationToken(email, null,
                java.util.Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private void times(UsernamePasswordAuthenticationToken who, Action action, int n) {
        for (int i = 0; i < n; i++) limits.check(who, action);
    }

    @Test
    void oltreIlLimiteOrario429ConRetryAfterEMessaggio() {
        var mario = user("mario@devnotes.it", "ROLE_USER");
        times(mario, Action.COMMENT, 20);

        var ex = assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.COMMENT));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), ex.getStatusCode().value());
        assertEquals("Hai scritto molti commenti in poco tempo: riprova tra 60 minuti", ex.getReason());
        assertEquals("3600", ex.getHeaders().getFirst(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void laFinestraScorre() {
        var mario = user("mario@devnotes.it", "ROLE_USER");
        times(mario, Action.COMMENT, 10);
        clock.advance(Duration.ofMinutes(30));
        times(mario, Action.COMMENT, 10);
        assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.COMMENT));

        // dopo un'ora dai primi 10 si liberano 10 posti
        clock.advance(Duration.ofMinutes(31));
        assertDoesNotThrow(() -> times(mario, Action.COMMENT, 10));
        assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.COMMENT));
    }

    @Test
    void noteLimiteOrarioEGiornaliero() {
        var mario = user("mario@devnotes.it", "ROLE_USER");
        for (int h = 0; h < 3; h++) {
            times(mario, Action.NOTE_CREATE, 10);
            assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.NOTE_CREATE));
            clock.advance(Duration.ofMinutes(61));
        }
        // 30 in giornata: anche se l'ora è nuova, si aspetta il giorno dopo
        var ex = assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.NOTE_CREATE));
        assertTrue(ex.getReason().endsWith("ore"), ex.getReason());
    }

    @Test
    void unRifiutoNonConsumaPosti() {
        var mario = user("mario@devnotes.it", "ROLE_USER");
        times(mario, Action.NOTE_CREATE, 10);
        for (int i = 0; i < 50; i++) {
            assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.NOTE_CREATE));
        }
        clock.advance(Duration.ofMinutes(61));
        assertDoesNotThrow(() -> times(mario, Action.NOTE_CREATE, 10));
    }

    @Test
    void utentiEAzioniHannoContatoriSeparati() {
        var mario = user("mario@devnotes.it", "ROLE_USER");
        var anna = user("anna@devnotes.it", "ROLE_USER");
        times(mario, Action.COMMENT, 20);

        assertDoesNotThrow(() -> limits.check(anna, Action.COMMENT));
        assertDoesNotThrow(() -> limits.check(mario, Action.REACTION));
    }

    @Test
    void adminEModeratoriEsenti() {
        for (var who : List.of(user("admin@devnotes.it", "ROLE_ADMIN"), user("mod@devnotes.it", "ROLE_USER", "ROLE_MODERATOR"))) {
            assertDoesNotThrow(() -> times(who, Action.NOTE_CREATE, 100));
        }
    }

    @Test
    void piuImmaginiInUnInvioContanoTutte() {
        var mario = user("mario@devnotes.it", "ROLE_USER");
        limits.check(mario, Action.IMAGE, 25);
        assertThrows(LoginProtection.TooManyAttemptsException.class, () -> limits.check(mario, Action.IMAGE, 6));
        assertDoesNotThrow(() -> limits.check(mario, Action.IMAGE, 5));
    }
}
