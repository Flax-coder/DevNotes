package io.github.flaxcoder.devnotes.controllers.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

/**
 * Tipo di nota sul database vero, passando da sicurezza + controller (form multipart come il frontend).
 * @Transactional: a fine test tutto viene annullato.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class NoteTypesIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ArticleRepository articleRepository;

    private User author;

    @BeforeEach
    void setUp() {
        String t = "nt" + UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername(t);
        u.setHandle(t);
        u.setEmail(t + "@test.devnotes");
        u.setPassword("x");
        author = userRepository.save(u);
    }

    private MockMultipartHttpServletRequestBuilder newNote(String noteType) {
        return newNote(noteType, "titolo");
    }

    private MockMultipartHttpServletRequestBuilder newNote(String noteType, String title) {
        var req = multipart("/api/articles");
        req.param("title", title).param("subtitle", "sottotitolo").param("body", "testo");
        if (noteType != null) req.param("noteType", noteType);
        req.with(user(author.getEmail()));
        return req;
    }

    @Test
    void senzaTipoLaNotaEHoImparato() throws Exception {
        mvc.perform(newNote(null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteType").value("TIL"));
    }

    @Test
    void ilTipoScelto() throws Exception {
        mvc.perform(newNote("BUG_FIX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteType").value("BUG_FIX"));
    }

    @Test
    void tipoSconosciuto400() throws Exception {
        mvc.perform(newNote("PIPPO")).andExpect(status().isBadRequest());
    }

    @Test
    void modificaSenzaTipoLoLasciaInvariato() throws Exception {
        mvc.perform(newNote("PROJECT")).andExpect(status().isOk());
        Long id = articleRepository.findByUser(author).get(0).getId();

        var edit = multipart("/api/articles/mine/{id}", id);
        edit.with(r -> { r.setMethod("PUT"); return r; });
        mvc.perform(edit.param("title", "nuovo").param("subtitle", "s").param("body", "b")
                        .with(user(author.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteType").value("PROJECT"));

        assertEquals(NoteType.PROJECT, articleRepository.findById(id).orElseThrow().getNoteType());
    }

    @Test
    void laHomeFiltraPerTipo() throws Exception {
        String title = "bug " + author.getHandle();
        mvc.perform(newNote("BUG_FIX", title));
        mvc.perform(newNote("GUIDE"));

        mvc.perform(get("/api/articles").param("type", "BUG_FIX").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.noteType != 'BUG_FIX')]").isEmpty())
                .andExpect(jsonPath("$.items[?(@.title == '" + title + "')]").isNotEmpty());
    }

    @Test
    void homeConTipoSconosciuto400() throws Exception {
        mvc.perform(get("/api/articles").param("type", "PIPPO")).andExpect(status().isBadRequest());
    }

    @Test
    void ilProfiloContaLeNotePerTipo() throws Exception {
        mvc.perform(newNote("BUG_FIX"));
        mvc.perform(newNote("BUG_FIX"));
        mvc.perform(newNote(null));

        mvc.perform(get("/api/users/{handle}", author.getHandle()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.noteTypeCounts.TIL").value(1))
                .andExpect(jsonPath("$.noteTypeCounts.BUG_FIX").value(2))
                .andExpect(jsonPath("$.noteTypeCounts.GUIDE").doesNotExist())
                .andExpect(jsonPath("$.articles").doesNotExist());
    }

    @Test
    void leNoteDelProfiloArrivanoAPagineEFiltratePerTipo() throws Exception {
        mvc.perform(newNote("BUG_FIX"));
        mvc.perform(newNote("BUG_FIX"));
        mvc.perform(newNote(null));

        mvc.perform(get("/api/users/{handle}/articles", author.getHandle()).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.totalElements").value(-1));

        mvc.perform(get("/api/users/{handle}/articles", author.getHandle()).param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));

        mvc.perform(get("/api/users/{handle}/articles", author.getHandle()).param("type", "BUG_FIX"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[?(@.noteType != 'BUG_FIX')]").isEmpty());

        mvc.perform(get("/api/users/{handle}/articles", "nessuno-cosi")).andExpect(status().isNotFound());
    }
}
