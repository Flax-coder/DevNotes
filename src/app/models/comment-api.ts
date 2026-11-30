export type CommentApiDto = {
  id: number;
  body: string;
  authorName: string | null;
  authorAvatarUrl: string | null;
  createdAt?: string;
};
