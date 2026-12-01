import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';
import { AdminArticleDto, UpdateAdminArticleRequest } from '../models/admin-article-api';

/** Gestione articoli dal pannello admin (endpoint /api/admin/articles). */
@Injectable({ providedIn: 'root' })
export class AdminArticlesService {
  private baseUrl = `${environment.apiBaseUrl}/api/admin/articles`;

  constructor(private http: HttpClient) {}

  getArticles(): Observable<AdminArticleDto[]> {
    return this.http.get<AdminArticleDto[]>(this.baseUrl);
  }

  getArticleById(id: number): Observable<AdminArticleDto> {
    return this.http.get<AdminArticleDto>(`${this.baseUrl}/${id}`);
  }

  updateArticle(id: number, payload: UpdateAdminArticleRequest): Observable<AdminArticleDto> {
    return this.http.put<AdminArticleDto>(`${this.baseUrl}/${id}`, payload);
  }

  deleteArticle(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
