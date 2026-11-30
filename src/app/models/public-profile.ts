import { ArticleApiDto } from './article-api';

/** Profilo pubblico (GET /api/users/{handle}): mai email o dati privati. */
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
  likesReceivedCount: number;
  articles: ArticleApiDto[];
};
