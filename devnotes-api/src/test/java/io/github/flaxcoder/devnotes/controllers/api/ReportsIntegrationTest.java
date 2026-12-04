package io.github.flaxcoder.devnotes.controllers.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.Comment;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import jakarta.persistence.EntityManager;

/** Segnalazioni e loro gestione, sul database vero (V12). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportsIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ArticleRepository articleRepository;
    @Autowired CommentRepository commentRepository;
    @Autowired EntityManager em;

    private User author;
    private User reader;
    private User other;
    private Long articleId;
    private Long commentId;

    @BeforeEach
    void setUp() {
        String t = UUID.randomUUID().toString().substring(0, 8);
        author = newUser("autore_" + t);
        reader = newUser("lettore_" + t);
        other = newUser("altro_" + t);

        Article a = new Article();
        a.setTitle("Nota segnalata " + t);
        a.setSubtitle("sottotitolo");
        a.setBody("testo");
        a.setUser(author);
        a.setStatus(ArticleStatus.PUBLISHED);
        a = articleRepository.save(a);
        articleId = a.getId();

        Comment c = new Comment();
        c.setBody("Commento   molesto\n su più righe");
        c.setArticle(a);
        c.setUser(author);
        commentId = commentRepository.save(c).getId();
        // la moderazione mostra solo le segnalazioni di questo test
        em.createNativeQuery("UPDATE reports SET status = 'RESOLVED' WHERE status = 'OPEN'").executeUpdate();
    }

    private User newUser(String handle) {
        User u = new User();
        u.setUsername(handle);
        u.setHandle(handle);
        u.setEmail(handle + "@test.devnotes");
        u.setPassword("x");
        return userRepository.save(u);
    }

    private ResultActions report(User who, String type, Long id, String reason, String note) throws Exception {
        String n = note == null ? "" : ",\"note\":\"" + note + "\"";
        return mvc.perform(post("/api/reports").with(user(who.getEmail()).roles("USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"" + type + "\",\"targetId\":" + id + ",\"reason\":\"" + reason + "\"" + n + "}"));
    }

    private ResultActions moderation() throws Exception {
        return mvc.perform(get("/api/moderation/reports").with(user("mod@test.devnotes").roles("MODERATOR")));
    }

    private ResultActions resolve(String type, Long id, String action) throws Exception {
        User mod = newUser("mod_" + UUID.randomUUID().toString().substring(0, 8));
        return mvc.perform(post("/api/moderation/reports/resolve").with(user(mod.getEmail()).roles("MODERATOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"" + type + "\",\"targetId\":" + id + ",\"action\":\"" + action + "\"}"));
    }

    @Test
    void segnalazioneUnaVoltaSolaPerContenuto() throws Exception {
        report(reader, "ARTICLE", articleId, "SPAM", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyReported").value(false));
        report(reader, "ARTICLE", articleId, "OFFENSIVE", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyReported").value(true));
    }

    @Test
    void nonSiSegnalaUnProprioContenuto() throws Exception {
        report(author, "ARTICLE", articleId, "SPAM", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Non puoi segnalare un tuo contenuto"));
        report(author, "COMMENT", commentId, "SPAM", null).andExpect(status().isBadRequest());
    }

    @Test
    void altroRichiedeUnaSpiegazione() throws Exception {
        report(reader, "ARTICLE", articleId, "OTHER", " ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Spiega brevemente il motivo della segnalazione"));
        report(reader, "ARTICLE", articleId, "OTHER", "Copiato da un blog").andExpect(status().isOk());
    }

    @Test
    void contenutiNascostiOInesistentiNonSiSegnalano() throws Exception {
        Article a = articleRepository.findById(articleId).orElseThrow();
        a.setStatus(ArticleStatus.HIDDEN);
        articleRepository.save(a);

        report(reader, "ARTICLE", articleId, "SPAM", null).andExpect(status().isNotFound());
        report(reader, "COMMENT", commentId, "SPAM", null).andExpect(status().isNotFound());
        report(reader, "ARTICLE", 999_999_999L, "SPAM", null).andExpect(status().isNotFound());
    }

    @Test
    void soloModeratoriEAdminVedonoLeSegnalazioni() throws Exception {
        mvc.perform(get("/api/moderation/reports").with(user(reader.getEmail()).roles("USER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/moderation/reports").with(user("admin@test.devnotes").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void iModeratoriVedonoQuanteEPercheMaNonChi() throws Exception {
        report(reader, "ARTICLE", articleId, "SPAM", null);
        report(other, "ARTICLE", articleId, "SECRET", "C'è una chiave AWS nel codice");
        report(reader, "COMMENT", commentId, "OFFENSIVE", null);

        moderation().andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("ARTICLE"))
                .andExpect(jsonPath("$[0].count").value(2))
                .andExpect(jsonPath("$[0].reasons.length()").value(2))
                .andExpect(jsonPath("$[0].reasons[1].label").value("Contiene password, chiavi o altri segreti"))
                .andExpect(jsonPath("$[0].notes[0]").value("C'è una chiave AWS nel codice"))
                .andExpect(jsonPath("$[0].authorHandle").value(author.getHandle()))
                .andExpect(jsonPath("$[1].type").value("COMMENT"))
                .andExpect(jsonPath("$[1].articleId").value(articleId))
                .andExpect(jsonPath("$[1].excerpt").value("Commento molesto su più righe"))
                // chi ha segnalato non compare da nessuna parte
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(reader.getHandle()))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(other.getHandle()))));
    }

    @Test
    void nascondereLaNotaChiudeLeSueSegnalazioni() throws Exception {
        report(reader, "ARTICLE", articleId, "SPAM", null);
        report(other, "ARTICLE", articleId, "SPAM", null);

        resolve("ARTICLE", articleId, "HIDE").andExpect(status().isOk());

        assertEquals(ArticleStatus.HIDDEN, articleRepository.findById(articleId).orElseThrow().getStatus());
        moderation().andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void ignorareLasciaLaNotaPubblicata() throws Exception {
        report(reader, "ARTICLE", articleId, "MISLEADING", null);

        resolve("ARTICLE", articleId, "DISMISS").andExpect(status().isOk());

        assertEquals(ArticleStatus.PUBLISHED, articleRepository.findById(articleId).orElseThrow().getStatus());
        moderation().andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void eliminareIlCommentoCancellaAncheLeSegnalazioni() throws Exception {
        report(reader, "COMMENT", commentId, "OFFENSIVE", "Insulti");

        resolve("COMMENT", commentId, "DELETE").andExpect(status().isOk());
        em.flush();

        assertFalse(commentRepository.existsById(commentId));
        assertEquals(0L, ((Number) em.createNativeQuery("SELECT COUNT(*) FROM reports WHERE comment_id = :id")
                .setParameter("id", commentId).getSingleResult()).longValue());
    }

    @Test
    void azioneSbagliataPerIlTipoRifiutata() throws Exception {
        resolve("COMMENT", commentId, "HIDE").andExpect(status().isBadRequest());
        resolve("ARTICLE", articleId, "DELETE").andExpect(status().isBadRequest());
    }

    @Test
    void eliminandoChiHaSegnalatoSparisconoLeSueSegnalazioni() throws Exception {
        report(reader, "ARTICLE", articleId, "SPAM", null);
        em.flush();

        em.createNativeQuery("DELETE FROM users WHERE id = :id").setParameter("id", reader.getId()).executeUpdate();

        assertEquals(0L, ((Number) em.createNativeQuery("SELECT COUNT(*) FROM reports WHERE reporter_id = :id")
                .setParameter("id", reader.getId()).getSingleResult()).longValue());
    }
}
