package it.aulab.chronicles.dtos.api;

/** Risposta di segui/smetti di seguire: stato aggiornato e nuovo numero di follower. */
public record FollowStateDto(boolean following, long followersCount) {}
