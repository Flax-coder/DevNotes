import { ImageApiDto } from './image-api';

export type ArticleApiDto = {

  id: number;
  title: string;

  subtitle?: string | null;
  body?: string | null;
  publishDate?: string | null;
  /** PUBLISHED oppure HIDDEN (nascosto da un moderatore). */
  status?: 'PUBLISHED' | 'HIDDEN' | null;

  authorName?: string | null;
  /** Handle dell'autore per il link al profilo (/u/{handle}). */
  authorHandle?: string | null;
  /** Foto profilo dell'autore; se manca si mostra l'iniziale. */
  authorAvatarUrl?: string | null;
  /** Tag liberi in ordine alfabetico (es. ["java", "spring-boot"]). */
  tags?: string[];
  categoryName?: string | null;

  imageUrl?: string | null;
  images?: ImageApiDto[];

  likesCount?: number;
  commentsCount?: number;
  likedByCurrentUser?: boolean;
};
