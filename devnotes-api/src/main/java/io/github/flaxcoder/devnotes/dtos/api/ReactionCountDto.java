package io.github.flaxcoder.devnotes.dtos.api;

import io.github.flaxcoder.devnotes.models.ReactionType;

/** Una reazione di un articolo: quante volte è stata data e se l'ha data l'utente loggato (false per i visitatori). */
public record ReactionCountDto(ReactionType type, long count, boolean reacted) {}
