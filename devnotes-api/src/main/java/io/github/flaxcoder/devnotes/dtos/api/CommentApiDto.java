package io.github.flaxcoder.devnotes.dtos.api;

import java.time.LocalDate;

/**
 * Commento come lo vede il frontend: solo dati pubblici dell'autore
 * (niente email, ruoli o altri dati dell'utente).
 */
public record CommentApiDto(
        Long id,
        String body,
        LocalDate createdAt,
        String authorName,
        String authorHandle,
        String authorAvatarUrl
) {}
