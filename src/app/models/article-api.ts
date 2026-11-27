import { ImageApiDto } from './image-api';

export type ArticleApiDto = {

  id: number;
  title: string;

  subtitle?: string | null;
  body?: string | null;
  publishDate?: string | null;
  isAccepted?: boolean | null;

  authorName?: string | null;
  categoryName?: string | null;

  imageUrl?: string | null;
  images?: ImageApiDto[];

  likesCount?: number;
  commentsCount?: number;
  likedByCurrentUser?: boolean;
};
