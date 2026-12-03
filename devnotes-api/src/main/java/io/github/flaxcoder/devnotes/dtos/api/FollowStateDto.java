package io.github.flaxcoder.devnotes.dtos.api;

/** Risposta di segui/smetti di seguire: stato aggiornato e nuovo numero di follower. */
public record FollowStateDto(boolean following, long followersCount) {}
