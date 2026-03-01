export type AdminArticleDto = {
  id: number;
  title: string;
  subtitle?: string | null;
  body?: string | null;
  publishDate?: string | null;
  isAccepted?: boolean | null;

  authorName?: string | null;
  categoryName?: string | null;
  imageUrl?: string | null;

  categoryId?: number | null;

  imagesCount?: number;
};

export type UpdateAdminArticleRequest = {
  title?: string | null;
  subtitle?: string | null;
  body?: string | null;
  isAccepted?: boolean | null;
  categoryId?: number | null;
};