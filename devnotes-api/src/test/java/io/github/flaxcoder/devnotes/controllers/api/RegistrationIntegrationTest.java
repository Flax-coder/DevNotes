package io.github.flaxcoder.devnotes.controllers.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.EmailService;
import io.github.flaxcoder.devnotes.services.UnverifiedAccountsCleanup;
import jakarta.persistence.EntityManager;

/**
 * Registrazione con conferma dell'email e cambio email dal profilo, sul database vero (V10).
 * Le email non partono: EmailService è finto e se ne leggono i link.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistrationIntegrationTest {

    private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

    @MockitoBean EmailService emailService;

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired UnverifiedAccountsCleanup cleanup;
    @Autowired EntityManager em;

    private String t;
    private String email;
    private String ip;

    @BeforeEach
    void setUp() {
        t = UUID.randomUUID().toString().substring(0, 8);
        email = "reg_" + t + "@test.devnotes";
        ip = "10.88." + (NEXT_IP.get() / 250) + "." + (NEXT_IP.getAndIncrement() % 250);
    }

    private ResultActions register(String email, String handle, String password) throws Exception {
        String h = handle == null ? "" : ",\"handle\":\"" + handle + "\"";
        return mvc.perform(post("/api/auth/register").with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"Reg " + t + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"" + h + "}"));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(r -> { r.setRemoteAddr(ip); return r; })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private ResultActions confirm(String token) throws Exception {
        return mvc.perform(post("/api/auth/email/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + token + "\"}"));
    }

    /** I token dei link inviati a quell'indirizzo, nell'ordine. */
    private List<String> tokensSentTo(String to, int count) {
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(count)).sendHtmlEmail(eq(to), anyString(), text.capture(), anyString());
        return text.getAllValues().stream().map(body -> {
            Matcher m = Pattern.compile("conferma-email[?]token=([A-Za-z0-9_-]+)").matcher(body);
            return m.find() ? m.group(1) : null;
        }).toList();
    }

    private String tokenSentTo(String to) {
        return tokensSentTo(to, 1).get(0);
    }

    @Test
    void registrazioneConfermaELogin() throws Exception {
        register(email, null, "password-1").andExpect(status().isAccepted());

        User u = userRepository.findByEmail(email);
        assertNotNull(u);
        assertNull(u.getEmailVerifiedAt());

        // password giusta ma email non confermata: niente token
        login(email, "password-1").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.token").doesNotExist());
        // password sbagliata: il solito 401, non si scopre che l'account esiste
        login(email, "sbagliata").andExpect(status().isUnauthorized());

        confirm(tokenSentTo(email)).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("VERIFIED"));

        login(email, "password-1").andExpect(status().isOk()).andExpect(jsonPath("$.token").exists());
    }

    @Test
    void emailGiaIscrittaStessaRispostaEAvvisoAlTitolare() throws Exception {
        register(email, null, "password-1").andExpect(status().isAccepted());
        confirm(tokenSentTo(email)).andExpect(status().isOk());
        clearInvocations(emailService);

        register(email, null, "password-altro").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.ok").value(true));

        // nessun secondo account, password invariata, e il titolare riceve un avviso senza link di conferma
        assertEquals(1L, ((Number) em.createNativeQuery("SELECT COUNT(*) FROM users WHERE email = :e")
                .setParameter("e", email).getSingleResult()).longValue());
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendHtmlEmail(eq(email), subject.capture(), anyString(), anyString());
        assertEquals("Hai già un account DevNotes", subject.getValue());
        login(email, "password-altro").andExpect(status().isUnauthorized());
    }

    @Test
    void handleGiaPresoErroreChiaroQualunqueSiaLEmail() throws Exception {
        String handle = "reg_" + t;
        register(email, handle, "password-1").andExpect(status().isAccepted());

        // lo stesso 409 con email nuova o già iscritta: l'handle non rivela niente sull'email
        register("altra_" + t + "@test.devnotes", handle, "password-1").andExpect(status().isConflict());
        register(email, handle, "password-1").andExpect(status().isConflict());
    }

    @Test
    void passwordCortaRifiutataDalServer() throws Exception {
        register(email, null, "corta").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La password deve avere almeno 8 caratteri"));
        verifyNoInteractions(emailService);
    }

    @Test
    void reinvioDelLinkSoloPerAccountInAttesa() throws Exception {
        register(email, null, "password-1").andExpect(status().isAccepted());

        mvc.perform(post("/api/auth/email/resend").with(r -> { r.setRemoteAddr(ip); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/auth/email/resend").with(r -> { r.setRemoteAddr(ip); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nessuno_" + t + "@test.devnotes\"}"))
                .andExpect(status().isAccepted());

        List<String> tokens = tokensSentTo(email, 2);
        // entrambi i link funzionano finché uno non viene usato
        confirm(tokens.get(1)).andExpect(status().isOk());
        confirm(tokens.get(0)).andExpect(status().isBadRequest());
    }

    @Test
    void troppeRegistrazioniDallaStessaReteBloccate() throws Exception {
        for (int i = 0; i < 5; i++) {
            register("r" + i + "_" + t + "@test.devnotes", null, "password-1").andExpect(status().isAccepted());
        }
        register("r5_" + t + "@test.devnotes", null, "password-1").andExpect(status().isTooManyRequests());
    }

    @Test
    void linkInventatoRifiutato() throws Exception {
        confirm("inventato").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Il link non è valido o è scaduto"));
    }

    @Test
    void accountMaiConfermatiCancellatiDopo48Ore() throws Exception {
        register(email, null, "password-1").andExpect(status().isAccepted());
        User u = userRepository.findByEmail(email);
        em.flush();
        em.createNativeQuery("UPDATE users SET created_at = NOW() - INTERVAL 49 HOUR WHERE id = :id")
                .setParameter("id", u.getId()).executeUpdate();
        em.clear();

        cleanup.run();

        assertNull(userRepository.findByEmail(email));
        assertEquals(0L, ((Number) em.createNativeQuery("SELECT COUNT(*) FROM email_tokens WHERE user_id = :id")
                .setParameter("id", u.getId()).getSingleResult()).longValue());
        // l'email torna libera
        register(email, null, "password-2").andExpect(status().isAccepted());
        assertNotNull(userRepository.findByEmail(email));
    }

    @Test
    void cambioEmailDalProfiloValeSoloDopoIlLink() throws Exception {
        register(email, null, "password-1").andExpect(status().isAccepted());
        confirm(tokenSentTo(email)).andExpect(status().isOk());
        clearInvocations(emailService);
        String jwt = com.jayway.jsonpath.JsonPath.read(
                login(email, "password-1").andReturn().getResponse().getContentAsString(), "$.token");

        String nuova = "nuova_" + t + "@test.devnotes";
        mvc.perform(put("/api/users/me").header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Reg " + t + "\",\"email\":\"" + nuova + "\",\"currentPassword\":\"password-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailChangePending").value(true));

        // per ora non cambia niente; al vecchio indirizzo arriva un avviso
        assertNotNull(userRepository.findByEmail(email));
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendHtmlEmail(eq(email), subject.capture(), anyString(), anyString());
        assertEquals("Richiesta di cambio email su DevNotes", subject.getValue());

        confirm(tokenSentTo(nuova)).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("EMAIL_CHANGED"));

        assertNull(userRepository.findByEmail(email));
        login(nuova, "password-1").andExpect(status().isOk());
    }

    @Test
    void cambioVersoEmailGiaUsataNonInviaNienteMaRispondeUguale() throws Exception {
        String altra = "altra_" + t + "@test.devnotes";
        register(altra, null, "password-1").andExpect(status().isAccepted());
        register(email, null, "password-1").andExpect(status().isAccepted());
        confirm(tokenSentTo(email)).andExpect(status().isOk());
        clearInvocations(emailService);
        String jwt = com.jayway.jsonpath.JsonPath.read(
                login(email, "password-1").andReturn().getResponse().getContentAsString(), "$.token");

        mvc.perform(put("/api/users/me").header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Reg " + t + "\",\"email\":\"" + altra + "\",\"currentPassword\":\"password-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailChangePending").value(true));

        verify(emailService, never()).sendHtmlEmail(eq(altra), anyString(), anyString(), anyString());
        // entrambi gli account restano com'erano
        assertNotNull(userRepository.findByEmail(email));
        assertFalse(userRepository.findByEmail(altra).getId().equals(userRepository.findByEmail(email).getId()));
    }
}
