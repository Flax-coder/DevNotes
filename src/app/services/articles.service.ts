import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { ArticleApi } from '../models/article-api';
import { CategoryDto } from '../models/category.dto';

@Injectable({ providedIn: 'root' })
export class ArticlesService {
  private articlesUrl = `${environment.apiBaseUrl}/api/articles`;
  private categoriesUrl = `${environment.apiBaseUrl}/api/categories`;
  private reviewUrl = `${environment.apiBaseUrl}/api/review`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<ArticleApi[]> {
    return this.http.get<ArticleApi[]>(this.articlesUrl);
  }

  getById(id: number): Observable<ArticleApi> {
    return this.http.get<ArticleApi>(`${this.articlesUrl}/${id}`);
  }

  create(payload: any, file?: File | null) {
    const fd = new FormData();
    fd.append('title', payload.title);
    fd.append('subtitle', payload.subtitle ?? '');
    fd.append('body', payload.body);
    if (payload.publishDate) fd.append('publishDate', payload.publishDate);
    if (payload.categoryId != null) fd.append('category.id', String(payload.categoryId));

    if (file) fd.append('file', file);

    return this.http.post(`${this.articlesUrl}`, fd);
  }

  getCategories(): Observable<CategoryDto[]> {
    return this.http.get<CategoryDto[]>(this.categoriesUrl);
  }

  getPending(): Observable<ArticleApi[]> {
    return this.http.get<ArticleApi[]>(`${this.reviewUrl}/articles/pending`);
  }

  accept(id: number) {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/accept`, {});
  }

  reject(id: number) {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/reject`, {});
  }
}