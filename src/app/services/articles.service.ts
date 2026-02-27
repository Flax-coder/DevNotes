import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

import { ArticleApiDto } from '../models/article-api';
import { CategoryDto } from '../models/category.dto';

export type ImageApiDto = {
  id: number;
  path: string;     
  url?: string;     
};

@Injectable({ providedIn: 'root' })
export class ArticlesService {
  private articlesUrl = `${environment.apiBaseUrl}/api/articles`;
  private categoriesUrl = `${environment.apiBaseUrl}/api/categories`;
  private reviewUrl = `${environment.apiBaseUrl}/api/review`;
  private imagesUrl = `${environment.apiBaseUrl}/api/images`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(this.articlesUrl);
  }

  getById(id: number): Observable<ArticleApiDto> {
    return this.http.get<ArticleApiDto>(`${this.articlesUrl}/${id}`);
  }

  search(q?: string): Observable<ArticleApiDto[]> {
    let params = new HttpParams();
    if (q && q.trim()) params = params.set('search', q.trim());
    return this.http.get<ArticleApiDto[]>(this.articlesUrl, { params });
  }

  getMine(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(`${this.articlesUrl}/mine`);
  }

  getWriterArticleById(id: number): Observable<ArticleApiDto> {
    return this.http.get<ArticleApiDto>(`${this.articlesUrl}/mine/${id}`);
  }

  create(payload: any, file?: File | null): Observable<ArticleApiDto> {
    const fd = this.toFormData(payload, file ?? null);
    return this.http.post<ArticleApiDto>(this.articlesUrl, fd);
  }

  update(id: number, payload: any, file?: File | null): Observable<ArticleApiDto> {
    const fd = this.toFormData(payload, file ?? null);
    return this.http.put<ArticleApiDto>(`${this.articlesUrl}/${id}`, fd);
  }

  updateWriter(id: number, payload: any, file?: File | null): Observable<ArticleApiDto> {
    const fd = this.toFormData(payload, file ?? null);
    return this.http.put<ArticleApiDto>(`${this.articlesUrl}/mine/${id}`, fd);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.articlesUrl}/${id}`);
  }

  getCategories(): Observable<CategoryDto[]> {
    return this.http.get<CategoryDto[]>(this.categoriesUrl);
  }

  getPending(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(`${this.reviewUrl}/articles/pending`);
  }

  accept(id: number): Observable<void> {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/accept`, {});
  }

  reject(id: number): Observable<void> {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/reject`, {});
  }

  getImages(articleId: number): Observable<ImageApiDto[]> {
    return this.http.get<ImageApiDto[]>(`${this.articlesUrl}/${articleId}/images`);
  }

  uploadImage(articleId: number, file: File): Observable<ImageApiDto> {
    const fd = new FormData();
    fd.append('file', file);
    return this.http.post<ImageApiDto>(`${this.articlesUrl}/${articleId}/images`, fd);
  }

  deleteImage(imageId: number): Observable<void> {
    return this.http.delete<void>(`${this.imagesUrl}/${imageId}`);
  }

  private toFormData(payload: any, file: File | null): FormData {
    const fd = new FormData();

    fd.append('title', payload.title ?? '');
    fd.append('subtitle', payload.subtitle ?? '');
    fd.append('body', payload.body ?? '');
    if (payload.publishDate) fd.append('publishDate', payload.publishDate);

    if (payload.categoryId !== null && payload.categoryId !== undefined && payload.categoryId !== '') {
      fd.append('category.id', String(payload.categoryId));
    }

    if (file) fd.append('file', file);

    return fd;
  }
}