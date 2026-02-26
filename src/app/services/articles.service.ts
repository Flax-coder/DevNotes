import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { ArticleApiDto } from '../models/article-api';
import { CategoryDto } from '../models/category.dto';

@Injectable({ providedIn: 'root' })
export class ArticlesService {
  private articlesUrl = `${environment.apiBaseUrl}/api/articles`;
  private categoriesUrl = `${environment.apiBaseUrl}/api/categories`;
  private reviewUrl = `${environment.apiBaseUrl}/api/review`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(this.articlesUrl);
  }

  getById(id: number): Observable<ArticleApiDto> {
    return this.http.get<ArticleApiDto>(`${this.articlesUrl}/${id}`);
  }

  getMine(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(`${this.articlesUrl}/mine`);
  }

  private toFormData(payload: any, file?: File | null): FormData {
    const fd = new FormData();
    fd.append('title', payload.title ?? '');
    fd.append('subtitle', payload.subtitle ?? '');
    fd.append('body', payload.body ?? '');
    if (payload.publishDate) fd.append('publishDate', payload.publishDate);

    if (payload.categoryId != null) fd.append('category.id', String(payload.categoryId));

    if (file) fd.append('file', file);
    return fd;
  }

  create(payload: any, file?: File | null) {
    const fd = this.toFormData(payload, file);
    return this.http.post(this.articlesUrl, fd);
  }

  update(id: number, payload: any, file?: File | null) {
    const fd = this.toFormData(payload, file);
    return this.http.put(`${this.articlesUrl}/${id}`, fd);
  }

  delete(id: number) {
    return this.http.delete<void>(`${this.articlesUrl}/${id}`);
  }

  getCategories(): Observable<CategoryDto[]> {
    return this.http.get<CategoryDto[]>(this.categoriesUrl);
  }

  getPending(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(`${this.reviewUrl}/articles/pending`);
  }

  accept(id: number) {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/accept`, {});
  }

  reject(id: number) {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/reject`, {});
  }

  getWriterArticleById(id: number) {
    return this.http.get<any>(`${environment.apiBaseUrl}/api/articles/mine/${id}`);
  }

  updateWriter(id: number, payload: any, file: File | null) {
    const fd = this.toFormData(payload, file);
    return this.http.put(`${environment.apiBaseUrl}/api/articles/mine/${id}`, fd);
  }

  search(q?: string): Observable<ArticleApiDto[]> {
    let params = new HttpParams();
    if (q && q.trim()) params = params.set('search', q.trim());

    return this.http.get<ArticleApiDto[]>(`${environment.apiBaseUrl}/api/articles`, { params });
  }
}