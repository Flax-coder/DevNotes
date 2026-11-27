import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';

@Injectable({
  providedIn: 'root',
})
export class PostLikesService {
  private apiUrl = 'http://localhost:8080/api/articles';

  constructor(private http: HttpClient) {}

  toggle(articleId: number) {
    return this.http.post<{ liked: boolean; likesCount: number }>(
      `${this.apiUrl}/${articleId}/like`,
      {}
    );
  }

  getCount(articleId: number) {
    return this.http.get<number>(
      `${this.apiUrl}/${articleId}/likes/count`
    );
  }
}