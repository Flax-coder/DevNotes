import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';
import { AdminArticleDto, UpdateAdminArticleRequest } from '../models/admin-article-api';

export type ArticleStatus = 'DRAFT' | 'PENDING' | 'APPROVED' | 'REJECTED' | 'PUBLISHED';

export type ArticleApiDto = {
  id: number;
  title: string;
  status: ArticleStatus;
  authorId?: number;
  authorEmail?: string;
  categoryIds?: number[];
  createdAt?: string;
  updatedAt?: string;
};

export type UpdateArticleStatusRequest = {
  status: ArticleStatus;
};

export type UpdateArticleCategoriesRequest = {
  categoryIds: number[];
};

@Injectable({ providedIn: 'root' })
export class AdminArticlesService {
  private baseUrl = `${environment.apiBaseUrl}/api/admin/articles`;

  constructor(private http: HttpClient) {}

  getArticles(filters?: {
    status?: ArticleStatus;
    authorId?: number;
    categoryId?: number;
    q?: string;
    page?: number;
    size?: number;
  }): Observable<ArticleApiDto[]> {
    let params = new HttpParams();
    if (!filters) filters = {};

    if (filters.status) params = params.set('status', filters.status);
    if (filters.authorId !== undefined) params = params.set('authorId', String(filters.authorId));
    if (filters.categoryId !== undefined) params = params.set('categoryId', String(filters.categoryId));
    if (filters.q) params = params.set('q', filters.q);
    if (filters.page !== undefined) params = params.set('page', String(filters.page));
    if (filters.size !== undefined) params = params.set('size', String(filters.size));

    return this.http.get<ArticleApiDto[]>(this.baseUrl, { params });
  }

  getArticleById(id: number): Observable<AdminArticleDto> {
    return this.http.get<AdminArticleDto>(`${this.baseUrl}/${id}`);
  }

  updateArticle(id: number, payload: UpdateAdminArticleRequest): Observable<AdminArticleDto> {
    return this.http.put<AdminArticleDto>(`${this.baseUrl}/${id}`, payload);
  }

  updateStatus(id: number, status: ArticleStatus): Observable<ArticleApiDto> {
    const payload: UpdateArticleStatusRequest = { status };
    return this.http.patch<ArticleApiDto>(`${this.baseUrl}/${id}/status`, payload);
  }

  updateCategories(id: number, categoryIds: number[]): Observable<ArticleApiDto> {
    const payload: UpdateArticleCategoriesRequest = { categoryIds };
    return this.http.patch<ArticleApiDto>(`${this.baseUrl}/${id}/categories`, payload);
  }

  deleteArticle(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}