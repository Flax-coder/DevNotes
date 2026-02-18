export interface ArticleApi {
  id: number;
  title: string;
  subtitle?: string;
  body: string;
  publishDate?: string;
  isAccepted?: boolean | null;

  authorName?: string | null;
  categoryName?: string | null;
  imageUrl?: string | null;
}
