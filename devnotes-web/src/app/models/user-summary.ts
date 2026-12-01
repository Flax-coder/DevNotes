/** Riga di un elenco di utenti (follower, seguiti, suggerimenti). */
export type UserSummary = {
  handle: string;
  displayName: string;
  avatarUrl: string | null;
  roleTitle: string | null;
};

/** Risposta di segui / smetti di seguire. */
export type FollowState = {
  following: boolean;
  followersCount: number;
};
