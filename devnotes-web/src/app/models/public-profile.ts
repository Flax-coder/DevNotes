import { NoteType } from './note-type';
import { TagUsage } from './tag';

/** Profilo pubblico (GET /api/users/{handle}): mai email o dati privati. Le note arrivano a parte, a pagine. */
export type PublicProfileDto = {
  handle: string;
  displayName: string;
  avatarUrl: string | null;
  bio: string | null;
  roleTitle: string | null;
  githubUrl: string | null;
  linkedinUrl: string | null;
  portfolioUrl: string | null;
  joinedAt: string | null;
  articlesCount: number;
  /** Note pubblicate per tipo, solo i tipi usati (es. { TIL: 4, BUG_FIX: 2 }). */
  noteTypeCounts: Partial<Record<NoteType, number>>;
  reactionsReceivedCount: number;
  followersCount: number;
  followingCount: number;
  /** Lo segui già? null per i visitatori e sul tuo stesso profilo. */
  followedByMe: boolean | null;
  /** Di cosa scrive: i suoi tag, dal più usato (al massimo 12). */
  topics: TagUsage[];
};
