package it.aulab.chronicles.dtos.api;

/** Riga di un elenco di utenti (follower, seguiti, suggerimenti): solo dati pubblici. */
public record UserSummaryDto(
        String handle,
        String displayName,
        String avatarUrl,
        String roleTitle
) {}
