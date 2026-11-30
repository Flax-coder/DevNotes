import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { environment } from '../../environments/environment';

/** Contatore dei like e se l'articolo piace all'utente loggato (false per i visitatori). */
export type LikeState = { likesCount: number; liked: boolean };

@Injectable({
  providedIn: 'root',
})
export class PostLikesService {
  private apiUrl = `${environment.apiBaseUrl}/api/articles`;

  constructor(private http: HttpClient) {}

  toggle(articleId: number) {
    return this.http.post<LikeState>(`${this.apiUrl}/${articleId}/like`, {});
  }

  getState(articleId: number) {
    return this.http.get<LikeState>(`${this.apiUrl}/${articleId}/likes`);
  }
}
