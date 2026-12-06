package io.github.flaxcoder.devnotes.dtos.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import io.github.flaxcoder.devnotes.models.NoteType;

/**
 * Profilo pubblico di un utente (pagina /u/{handle}).
 * Contiene solo dati che l'utente ha scelto di mostrare: mai email, ruoli o id interni.
 * Le note arrivano a parte e a pagine: GET /api/users/{handle}/articles.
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
        /** Note pubblicate per tipo, solo i tipi usati, nell'ordine dell'enum (es. {"TIL": 4, "BUG_FIX": 2}). */
        Map<NoteType, Long> noteTypeCounts,
        long reactionsReceivedCount,
        long followersCount,
        long followingCount,
        /** Lo segui già? null per i visitatori e quando guardi il tuo profilo. */
        Boolean followedByMe,
        /** Argomenti di cui scrive: i tag delle sue note, dal più usato (al massimo 12). */
        List<TagUsageDto> topics
) {}
