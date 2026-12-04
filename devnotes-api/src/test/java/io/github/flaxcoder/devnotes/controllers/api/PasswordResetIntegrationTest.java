package io.github.flaxcoder.devnotes.controllers.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.PasswordResetTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.EmailService;
import jakarta.persistence.EntityManager;

/**
 * Recupero password sul database vero (tabella V9), passando da sicurezza e controller.
 * Le email non partono: EmailService è finto e se ne legge il link.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PasswordResetIntegrationTest {

    @MockitoBean EmailService emailService;

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired PasswordResetTokenRepository tokenRepository;
    @Autowired PasswordEncoder encoder;
    @Autowired EntityManager em;

    private User user;

    @BeforeEach
    void setUp() {
        String t = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("reset_" + t);
        u.setHandle("reset_" + t);
        u.setEmail("reset_" + t + "@test.devnotes");
        u.setPassword(encoder.encode("vecchia-password"));
        u.setEmailVerifiedAt(java.time.Instant.now());
        user = userRepository.save(u);
    }

    private void forgot(String email) throws Exception {
        mvc.perform(post("/api/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
    }

    private org.springframework.test.web.servlet.ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/auth/password/reset").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\",\"password\":\"" + password + "\"}"));
    }

    private org.springframework.test.web.servlet.ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + password + "\"}"));
    }

    private String tokenFromEmail() {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendHtmlEmail(eq(user.getEmail()), anyString(), text.capture(), anyString());
        Matcher m = Pattern.compile("reimposta-password[?]token=([A-Za-z0-9_-]+)").matcher(text.getValue());
        assertTrue(m.find());
        return m.group(1);
    }

    @Test
    void percorsoCompletoDallEmailAlNuovoLogin() throws Exception {
        forgot(user.getEmail());
        String token = tokenFromEmail();

        reset(token, "nuova-password-1").andExpect(status().isNoContent());

        login("nuova-password-1").andExpect(status().isOk());
        login("vecchia-password").andExpect(status().isUnauthorized());

        // il link vale una volta sola
        reset(token, "altra-password-2")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Il link non è valido o è scaduto: chiedine uno nuovo"));
        assertEquals(0, tokenRepository.countRecent(user.getId(), java.time.Instant.EPOCH));
    }

    @Test
    void emailSconosciutaStessaRispostaENessunaEmail() throws Exception {
        forgot("nessuno-" + UUID.randomUUID() + "@test.devnotes");
        verifyNoInteractions(emailService);
    }

    @Test
    void passwordTroppoCortaRifiutata() throws Exception {
        forgot(user.getEmail());
        String token = tokenFromEmail();

        reset(token, "corta")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La password deve avere almeno 8 caratteri"));
    }

    @Test
    void emailNonValidaRifiutata() throws Exception {
        mvc.perform(post("/api/auth/password/forgot").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"non-una-email\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void eliminandoLUtenteSparisconoAncheISuoiLink() throws Exception {
        forgot(user.getEmail());
        em.flush();
        assertEquals(1, tokenRepository.countRecent(user.getId(), java.time.Instant.EPOCH));

        em.createNativeQuery("DELETE FROM users WHERE id = :id").setParameter("id", user.getId()).executeUpdate();

        assertEquals(0L, ((Number) em.createNativeQuery(
                "SELECT COUNT(*) FROM password_reset_tokens WHERE user_id = :id")
                .setParameter("id", user.getId()).getSingleResult()).longValue());
    }
}
