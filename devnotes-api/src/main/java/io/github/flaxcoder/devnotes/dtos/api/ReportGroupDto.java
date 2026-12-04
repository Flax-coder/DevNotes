package io.github.flaxcoder.devnotes.dtos.api;

import java.time.Instant;
import java.util.List;

/**
 * Per i moderatori: un contenuto segnalato con tutte le sue segnalazioni aperte.
 * Chi ha segnalato non compare: solo quante volte e perché.
 */
public record ReportGroupDto(
        String type,
        Long targetId,
        Long articleId,
        String articleTitle,
        /** Inizio del commento (solo per i commenti). */
        String excerpt,
        String authorName,
        String authorHandle,
        int count,
        List<ReasonCount> reasons,
        List<String> notes,
        Instant firstReportedAt,
        Instant lastReportedAt) {

    public record ReasonCount(String reason, String label, long count) {}
}
