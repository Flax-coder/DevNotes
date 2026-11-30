package it.aulab.chronicles.utils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.Principal;
import java.util.Arrays;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.User;

class SecurityUtilsTest {

    private static final String AUTHOR_EMAIL = "autore@devnotes.it";

    /** Utente loggato con email e ruoli, come lo crea JwtAuthFilter. */
    private static Principal loggedIn(String email, String... roles) {
        return new UsernamePasswordAuthenticationToken(
                email, null,
                Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private static Article article(Boolean isAccepted) {
        User author = new User();
        author.setEmail(AUTHOR_EMAIL);

        Article a = new Article();
        a.setUser(author);
        a.setIsAccepted(isAccepted);
        return a;
    }

    @Nested
    class CanViewArticle {

        @Test
        void articoloApprovatoVisibileAncheAiVisitatori() {
            assertTrue(SecurityUtils.canViewArticle(article(true), null));
        }

        @Test
        void articoloInAttesaNonVisibileAiVisitatori() {
            assertFalse(SecurityUtils.canViewArticle(article(null), null));
        }

        @Test
        void articoloRifiutatoNonVisibileAdAltriUtenti() {
            Principal altroWriter = loggedIn("altro@devnotes.it", "ROLE_WRITER");
            assertFalse(SecurityUtils.canViewArticle(article(false), altroWriter));
        }

        @Test
        void articoloInAttesaVisibileAllAutoreAncheConEmailInMaiuscolo() {
            Principal autore = loggedIn("AUTORE@devnotes.it", "ROLE_WRITER");
            assertTrue(SecurityUtils.canViewArticle(article(null), autore));
        }

        @Test
        void articoloInAttesaVisibileAiRevisori() {
            Principal revisore = loggedIn("rev@devnotes.it", "ROLE_REVISOR");
            assertTrue(SecurityUtils.canViewArticle(article(null), revisore));
        }

        @Test
        void articoloInAttesaVisibileAgliAdmin() {
            Principal admin = loggedIn("admin@devnotes.it", "ROLE_ADMIN");
            assertTrue(SecurityUtils.canViewArticle(article(false), admin));
        }
    }

    @Nested
    class CanEditArticleImages {

        @Test
        void autorePuoModificare() {
            Principal autore = loggedIn(AUTHOR_EMAIL, "ROLE_WRITER");
            assertTrue(SecurityUtils.canEditArticleImages(article(true), autore));
        }

        @Test
        void adminPuoModificare() {
            Principal admin = loggedIn("admin@devnotes.it", "ROLE_ADMIN");
            assertTrue(SecurityUtils.canEditArticleImages(article(true), admin));
        }

        @Test
        void altroWriterNonPuoModificare() {
            Principal altroWriter = loggedIn("altro@devnotes.it", "ROLE_WRITER");
            assertFalse(SecurityUtils.canEditArticleImages(article(true), altroWriter));
        }

        @Test
        void revisoreNonPuoModificare() {
            Principal revisore = loggedIn("rev@devnotes.it", "ROLE_REVISOR");
            assertFalse(SecurityUtils.canEditArticleImages(article(true), revisore));
        }

        @Test
        void visitatoreNonPuoModificare() {
            assertFalse(SecurityUtils.canEditArticleImages(article(true), null));
        }

        @Test
        void immagineSenzaArticoloSoloAdmin() {
            Principal writer = loggedIn(AUTHOR_EMAIL, "ROLE_WRITER");
            Principal admin = loggedIn("admin@devnotes.it", "ROLE_ADMIN");
            assertFalse(SecurityUtils.canEditArticleImages(null, writer));
            assertTrue(SecurityUtils.canEditArticleImages(null, admin));
        }
    }
}
