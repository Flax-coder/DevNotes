package io.github.flaxcoder.devnotes.utils;

import static io.github.flaxcoder.devnotes.models.ArticleStatus.HIDDEN;
import static io.github.flaxcoder.devnotes.models.ArticleStatus.PUBLISHED;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.Principal;
import java.util.Arrays;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.User;

class SecurityUtilsTest {

    private static final String AUTHOR_EMAIL = "autore@devnotes.it";

    /** Utente loggato con email e ruoli, come lo crea JwtAuthFilter. */
    private static Principal loggedIn(String email, String... roles) {
        return new UsernamePasswordAuthenticationToken(
                email, null,
                Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private static Article article(ArticleStatus status) {
        User author = new User();
        author.setEmail(AUTHOR_EMAIL);

        Article a = new Article();
        a.setUser(author);
        a.setStatus(status);
        return a;
    }

    @Nested
    class CanViewArticle {

        @Test
        void articoloPubblicatoVisibileAncheAiVisitatori() {
            assertTrue(SecurityUtils.canViewArticle(article(PUBLISHED), null));
        }

        @Test
        void articoloNascostoNonVisibileAiVisitatori() {
            assertFalse(SecurityUtils.canViewArticle(article(HIDDEN), null));
        }

        @Test
        void articoloNascostoNonVisibileAdAltriUtenti() {
            Principal altroUtente = loggedIn("altro@devnotes.it", "ROLE_USER");
            assertFalse(SecurityUtils.canViewArticle(article(HIDDEN), altroUtente));
        }

        @Test
        void articoloNascostoVisibileAllAutoreAncheConEmailInMaiuscolo() {
            Principal autore = loggedIn("AUTORE@devnotes.it", "ROLE_USER");
            assertTrue(SecurityUtils.canViewArticle(article(HIDDEN), autore));
        }

        @Test
        void articoloNascostoVisibileAiModeratori() {
            Principal moderatore = loggedIn("mod@devnotes.it", "ROLE_MODERATOR");
            assertTrue(SecurityUtils.canViewArticle(article(HIDDEN), moderatore));
        }

        @Test
        void articoloNascostoVisibileAgliAdmin() {
            Principal admin = loggedIn("admin@devnotes.it", "ROLE_ADMIN");
            assertTrue(SecurityUtils.canViewArticle(article(HIDDEN), admin));
        }
    }

    @Nested
    class CanEditArticleImages {

        @Test
        void autorePuoModificare() {
            Principal autore = loggedIn(AUTHOR_EMAIL, "ROLE_USER");
            assertTrue(SecurityUtils.canEditArticleImages(article(PUBLISHED), autore));
        }

        @Test
        void adminPuoModificare() {
            Principal admin = loggedIn("admin@devnotes.it", "ROLE_ADMIN");
            assertTrue(SecurityUtils.canEditArticleImages(article(PUBLISHED), admin));
        }

        @Test
        void altroUtenteNonPuoModificare() {
            Principal altroUtente = loggedIn("altro@devnotes.it", "ROLE_USER");
            assertFalse(SecurityUtils.canEditArticleImages(article(PUBLISHED), altroUtente));
        }

        @Test
        void moderatoreNonPuoModificare() {
            // Il moderatore nasconde/ripristina gli articoli, non ne modifica il contenuto.
            Principal moderatore = loggedIn("mod@devnotes.it", "ROLE_MODERATOR");
            assertFalse(SecurityUtils.canEditArticleImages(article(PUBLISHED), moderatore));
        }

        @Test
        void visitatoreNonPuoModificare() {
            assertFalse(SecurityUtils.canEditArticleImages(article(PUBLISHED), null));
        }

        @Test
        void immagineSenzaArticoloSoloAdmin() {
            Principal utente = loggedIn(AUTHOR_EMAIL, "ROLE_USER");
            Principal admin = loggedIn("admin@devnotes.it", "ROLE_ADMIN");
            assertFalse(SecurityUtils.canEditArticleImages(null, utente));
            assertTrue(SecurityUtils.canEditArticleImages(null, admin));
        }
    }
}
