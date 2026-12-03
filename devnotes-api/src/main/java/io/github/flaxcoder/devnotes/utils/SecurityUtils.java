package io.github.flaxcoder.devnotes.utils;

import java.security.Principal;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.User;

/**
 * Controlli di accesso riutilizzabili a partire dal Principal dell'utente loggato.
 * Il Principal è null per i visitatori anonimi: in quel caso tutti i metodi rispondono false.
 */
public final class SecurityUtils {

    private SecurityUtils() {}

    /** true se l'utente loggato ha almeno uno dei ruoli indicati (es. "ROLE_ADMIN"). */
    public static boolean hasAnyRole(Principal principal, String... roles) {
        if (!(principal instanceof Authentication auth)) return false;

        Set<String> wanted = Set.of(roles);
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(wanted::contains);
    }

    /** true se l'utente loggato è proprio {@code user} (il JWT identifica l'utente tramite email). */
    public static boolean isSameUser(User user, Principal principal) {
        return principal != null
                && user != null
                && user.getEmail() != null
                && user.getEmail().equalsIgnoreCase(principal.getName());
    }

    /**
     * Un articolo pubblicato è visibile a tutti; uno nascosto da un moderatore
     * solo al suo autore, ai moderatori e agli admin.
     */
    public static boolean canViewArticle(Article article, Principal principal) {
        if (article == null) return false;
        if (article.isPublished()) return true;

        return isSameUser(article.getUser(), principal)
                || hasAnyRole(principal, "ROLE_MODERATOR", "ROLE_ADMIN");
    }

    /** Le immagini di un articolo le possono modificare solo il suo autore o un admin. */
    public static boolean canEditArticleImages(Article article, Principal principal) {
        boolean isAuthor = article != null && isSameUser(article.getUser(), principal);
        return isAuthor || hasAnyRole(principal, "ROLE_ADMIN");
    }
}
