package io.github.flaxcoder.devnotes.dtos.api;

/** Stato dei like di un articolo; {@code liked} è sempre false per i visitatori anonimi. */
public record LikeStateDto(long likesCount, boolean liked) {}
