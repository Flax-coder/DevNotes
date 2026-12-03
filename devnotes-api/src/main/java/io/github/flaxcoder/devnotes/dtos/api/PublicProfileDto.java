package io.github.flaxcoder.devnotes.dtos.api;

import java.time.LocalDate;
import java.util.List;

/**
 * Profilo pubblico di un utente (pagina /u/{handle}).
 * Contiene solo dati che l'utente ha scelto di mostrare: mai email, ruoli o id interni.
 */
public record PublicProfileDto(
        String handle,
        String displayName,
        String avatarUrl,
        String bio,
        String roleTitle,
        String githubUrl,
        String linkedinUrl,
        String portfolioUrl,
        LocalDate joinedAt,
        long articlesCount,
        long reactionsReceivedCount,
        long followersCount,
        long followingCount,
        /** Lo segui già? null per i visitatori e quando guardi il tuo profilo. */
        Boolean followedByMe,
        List<ArticleApiDto> articles
) {}
