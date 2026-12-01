package it.aulab.chronicles.controllers.api;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Verifica, attraverso sicurezza + controller + ExceptionHandling, che gli errori
 * abbiano il codice HTTP giusto e un corpo JSON uniforme senza dettagli interni.
 * Solo richieste che NON modificano dati.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiErrorResponsesTest {

    @Autowired
    MockMvc mvc;

    @Test
    void articoloInesistente404() throws Exception {
        mvc.perform(get("/api/articles/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/articles/999999"));
    }

    @Test
    void commentiDiArticoloInesistente404() throws Exception {
        mvc.perform(get("/api/articles/999999/comments"))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginConCredenzialiSbagliate401SenzaDettagli() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nessuno@devnotes.test\",\"password\":\"sbagliata123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Credenziali non valide"));
    }

    @Test
    void jsonMalformato400NonErroreInterno() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{questo non è json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Richiesta non valida"));
    }

    @Test
    void azioneRiservataSenzaLogin401() throws Exception {
        mvc.perform(post("/api/articles/1/like"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenNonValidoTrattatoComeAnonimoNon500() throws Exception {
        // Su una rotta pubblica un token falso non deve rompere nulla...
        mvc.perform(get("/api/articles/1/likes")
                        .header("Authorization", "Bearer token.falso.davvero"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(false));

        // ...e su una rotta privata deve dare 401, non 500.
        mvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer token.falso.davvero"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profiloPubblicoInesistente404() throws Exception {
        mvc.perform(get("/api/users/handle_che_non_esiste_davvero"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Utente non trovato"));
    }

    @Test
    void profiloPrivatoMeRestaRiservatoAncheConLaRottaPubblica() throws Exception {
        // /api/users/{handle} è pubblico, ma /api/users/me deve continuare a richiedere il login
        mvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void seguireRichiedeIlLogin() throws Exception {
        mvc.perform(post("/api/users/qualcuno/follow"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void followerDiUnUtenteInesistente404() throws Exception {
        mvc.perform(get("/api/users/handle_che_non_esiste_davvero/followers"))
                .andExpect(status().isNotFound());
    }

    @Test
    void homePaginataConFormatoStabile() throws Exception {
        mvc.perform(get("/api/articles").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.hasNext").isBoolean());
    }

    @Test
    void suggerimentiPubbliciNonSonoScambiatiPerUnHandle() throws Exception {
        // "/api/users/suggestions" deve arrivare ai suggerimenti, non al profilo di un utente "suggestions"
        mvc.perform(get("/api/users/suggestions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void commentiPubbliciNonEspongonoEmail() throws Exception {
        mvc.perform(get("/api/articles/1/comments"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("email"))))
                .andExpect(content().string(not(containsString("password"))));
    }
}
