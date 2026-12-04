package io.github.flaxcoder.devnotes.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.models.PasswordResetToken;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.PasswordResetTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final String EMAIL = "mario@devnotes.it";
    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");

    @Mock UserRepository userRepository;
    @Mock PasswordResetTokenRepository tokenRepository;
    @Mock EmailService emailService;
    @Mock LoginProtection loginProtection;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private PasswordResetService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(userRepository, tokenRepository, encoder, emailService,
                Clock.fixed(NOW, ZoneOffset.UTC), "http://localhost:4200/", loginProtection);
        user = new User();
        user.setId(7L);
        user.setUsername("Mario");
        user.setEmail(EMAIL);
        user.setPassword(encoder.encode("vecchia-password"));
    }

    /** Il token contenuto nel link dell'email inviata. */
    private String tokenFromEmail() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendHtmlEmail(eq(EMAIL), anyString(), text.capture(), html.capture());
        // anche la versione HTML porta lo stesso link, cliccabile
        assertTrue(html.getValue().contains("href=\"http://localhost:4200/reimposta-password?token="), html.getValue());
        Matcher m = Pattern.compile("http://localhost:4200/reimposta-password[?]token=([A-Za-z0-9_-]+)").matcher(text.getValue());
        assertTrue(m.find(), text.getValue());
        return m.group(1);
    }

    private static HttpStatus statusOf(Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        return HttpStatus.valueOf(ex.getStatusCode().value());
    }

    @Test
    void inviaUnLinkESalvaSoloLImprontaDelToken() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);

        service.requestReset("  " + EMAIL + " ");

        String token = tokenFromEmail();
        assertEquals(43, token.length());

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(saved.capture());
        assertEquals(PasswordResetService.sha256(token), saved.getValue().getTokenHash());
        assertEquals(64, saved.getValue().getTokenHash().length());
        assertEquals(NOW.plus(Duration.ofMinutes(30)), saved.getValue().getExpiresAt());
        assertEquals(user, saved.getValue().getUser());
    }

    @Test
    void emailNonRegistrataNessunErroreENessunaEmail() {
        when(userRepository.findByEmail("nessuno@devnotes.it")).thenReturn(null);

        service.requestReset("nessuno@devnotes.it");   // nessuna eccezione: stessa risposta

        verifyNoInteractions(emailService, tokenRepository);
    }

    @Test
    void oltreTreRichiesteAllOraNonInviaAltreEmail() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(user);
        when(tokenRepository.countRecent(7L, NOW.minus(Duration.ofHours(1)))).thenReturn(3L);

        service.requestReset(EMAIL);

        verify(tokenRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void conUnLinkValidoCambiaLaPasswordEAnnullaTuttiILink() {
        PasswordResetToken t = new PasswordResetToken();
        t.setUser(user);
        t.setExpiresAt(NOW.plus(Duration.ofMinutes(10)));
        when(tokenRepository.findByTokenHash(PasswordResetService.sha256("abc"))).thenReturn(Optional.of(t));

        service.resetPassword("abc", "nuova-password");

        assertTrue(encoder.matches("nuova-password", user.getPassword()));
        verify(userRepository).save(user);
        verify(tokenRepository).deleteAllByUserId(7L);
        verify(loginProtection).passwordReset(EMAIL);   // l'account si sblocca
    }

    @Test
    void linkScadutoRifiutato() {
        PasswordResetToken t = new PasswordResetToken();
        t.setUser(user);
        t.setExpiresAt(NOW.minus(Duration.ofSeconds(1)));
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(t));

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.resetPassword("abc", "nuova-password")));
        assertTrue(encoder.matches("vecchia-password", user.getPassword()));
        verify(tokenRepository, never()).deleteAllByUserId(any());
    }

    @Test
    void linkInesistenteOVuotoRifiutato() {
        when(tokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.resetPassword("inventato", "nuova-password")));
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() -> service.resetPassword(" ", "nuova-password")));
        verify(userRepository, never()).save(any());
    }
}
