package io.github.flaxcoder.devnotes.controllers.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesRegex;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.EmailService;
import io.github.flaxcoder.devnotes.services.PasswordResetService;

/**
 * Limiti ai tentativi di login sul server vero (sicurezza + controller + DB).
 * Ogni test usa un IP diverso: i contatori sono in memoria e il contesto Spring è condiviso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginProtectionIntegrationTest {

    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    @MockitoBean EmailService emailService;

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder encoder;
    @Autowired PasswordResetService passwordResetService;

    private User user;
    private String ip;

    @BeforeEach
    void setUp() {
        String t = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("limite_" + t);
        u.setHandle("limite_" + t);
        u.setEmail("limite_" + t + "@test.devnotes");
        u.setPassword(encoder.encode("password-giusta"));
        u.setEmailVerifiedAt(java.time.Instant.now());
        user = userRepository.save(u);
        ip = "10.77.0." + NEXT_IP.getAndIncrement();
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private void fail(int times) throws Exception {
        for (int i = 0; i < times; i++) login(user.getEmail(), "sbagliata").andExpect(status().isUnauthorized());
    }

    @Test
    void dopoCinqueErroriAncheLaPasswordGiustaVieneRifiutata() throws Exception {
        fail(5);

        login(user.getEmail(), "password-giusta")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", matchesRegex("89[0-9]|900")))   // circa 15 minuti, in secondi
                .andExpect(jsonPath("$.message").value("Troppi tentativi di accesso: riprova tra 15 minuti"));
    }

    @Test
    void ilBloccoValeAncheScrivendoLEmailInMaiuscolo() throws Exception {
        fail(5);
        login(user.getEmail().toUpperCase(), "password-giusta").andExpect(status().isTooManyRequests());
    }

    @Test
    void unLoginRiuscitoAzzeraIlConteggio() throws Exception {
        fail(4);
        login(user.getEmail(), "password-giusta").andExpect(status().isOk());
        fail(4);
        login(user.getEmail(), "password-giusta").andExpect(status().isOk());
    }

    @Test
    void emailNonRegistrataBloccataAllaStessaManiera() throws Exception {
        String ghost = "fantasma-" + UUID.randomUUID() + "@test.devnotes";
        for (int i = 0; i < 5; i++) login(ghost, "x").andExpect(status().isUnauthorized());
        login(ghost, "x").andExpect(status().isTooManyRequests());
    }

    @Test
    void ventiErroriDalloStessoIpBloccanoAncheAltriAccount() throws Exception {
        for (int i = 0; i < 20; i++) {
            login("prova" + i + "-" + UUID.randomUUID() + "@test.devnotes", "x").andExpect(status().isUnauthorized());
        }
        login(user.getEmail(), "password-giusta").andExpect(status().isTooManyRequests());
    }

    @Test
    void reimpostareLaPasswordSbloccaLAccount() throws Exception {
        fail(5);
        login(user.getEmail(), "password-giusta").andExpect(status().isTooManyRequests());

        // il proprietario usa "Password dimenticata" (token letto dal servizio, l'email è finta)
        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        passwordResetService.requestReset(user.getEmail());
        org.mockito.Mockito.verify(emailService).sendHtmlEmail(
                org.mockito.ArgumentMatchers.eq(user.getEmail()), org.mockito.ArgumentMatchers.anyString(),
                captor.capture(), org.mockito.ArgumentMatchers.anyString());
        String token = captor.getValue().replaceAll("(?s).*token=([A-Za-z0-9_-]+).*", "$1");
        passwordResetService.resetPassword(token, "password-nuova");

        login(user.getEmail(), "password-nuova").andExpect(status().isOk());
    }

    @Test
    void passwordDimenticataMassimoDieciRichiesteAllOraPerIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/auth/password/forgot")
                            .with(r -> { r.setRemoteAddr(ip); return r; })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"x" + i + "@test.devnotes\"}"))
                    .andExpect(status().isAccepted());
        }
        mvc.perform(post("/api/auth/password/forgot")
                        .with(r -> { r.setRemoteAddr(ip); return r; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message", containsString("Troppe richieste")));
    }
}
