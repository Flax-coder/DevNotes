export type AdminArticleDto = {
  id: number;
  title: string;
  subtitle?: string | null;
  body?: string | null;
  publishDate?: string | null;
  /** PUBLISHED oppure HIDDEN (nascosto da un moderatore). */
  status?: 'PUBLISHED' | 'HIDDEN' | null;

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
  /** PUBLISHED oppure HIDDEN (nascosto da un moderatore). */
  status?: 'PUBLISHED' | 'HIDDEN' | null;
  categoryId?: number | null;
};