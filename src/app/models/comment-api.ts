export type CommentApiDto = {
  id: number;
  body: string;
  authorName: string | null;
  authorHandle: string | null;
  authorAvatarUrl: string | null;
  createdAt?: string;
};
