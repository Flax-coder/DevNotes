import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { environment } from '../../environments/environment';
import { CommentApiDto } from '../models/comment-api';

@Injectable({
  providedIn: 'root',
})
export class CommentsService {
  private apiUrl = `${environment.apiBaseUrl}/api/articles`;

  constructor(private http: HttpClient) {}

  getByArticle(articleId: number) {
    return this.http.get<CommentApiDto[]>(
      `${this.apiUrl}/${articleId}/comments`
    );
  }

  create(articleId: number, body: string) {
    return this.http.post<CommentApiDto>(
      `${this.apiUrl}/${articleId}/comments`,
      { body }
    );
  }
}
