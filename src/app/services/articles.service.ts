import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { environment } from '../../environments/environment';

import { ArticleApiDto } from '../models/article-api';
import { CategoryDto } from '../models/category.dto';
import { ImageApiDto } from '../models/image-api';

export type CreateArticlePayload = {
  title: string;
  subtitle: string;
  body: string;
  publishDate: string; // yyyy-MM-dd
  categoryId: number;
};

@Injectable({ providedIn: 'root' })
export class ArticlesService {
  private articlesUrl = `${environment.apiBaseUrl}/api/articles`;
  private categoriesUrl = `${environment.apiBaseUrl}/api/categories`;
  private reviewUrl = `${environment.apiBaseUrl}/api/review`;
  private imagesUrl = `${environment.apiBaseUrl}/api/images`; // DELETE /api/images/{id}

  constructor(private http: HttpClient) {}

  // --------------------
  // CATEGORIE
  // --------------------
  getCategories(): Observable<CategoryDto[]> {
    return this.http.get<CategoryDto[]>(this.categoriesUrl);
  }

  // --------------------
  // ARTICOLI (pubblico)
  // --------------------
  getAll(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(this.articlesUrl);
  }

  getById(id: number): Observable<ArticleApiDto> {
    return this.http.get<ArticleApiDto>(`${this.articlesUrl}/${id}`);
  }

  search(q: string): Observable<ArticleApiDto[]> {
    const params = new HttpParams().set('q', q);
    return this.http.get<ArticleApiDto[]>(`${this.articlesUrl}/search`, { params });
  }

  // --------------------
  // ARTICOLI (create)
  // --------------------
  create(payload: CreateArticlePayload): Observable<ArticleApiDto> {
    const fd = this.toFormData(payload, null);
    return this.http.post<ArticleApiDto>(this.articlesUrl, fd);
  }

  createWithImages(payload: CreateArticlePayload, files: File[]) {
    const fd = new FormData();

    fd.append('title', payload.title);
    fd.append('subtitle', payload.subtitle);
    fd.append('body', payload.body);

    fd.append('publishDate', payload.publishDate);

    fd.append('category.id', String(payload.categoryId));

    if (files?.length) {
      for (const f of files) {
        fd.append('file', f);
      }
    }

    return this.http.post<ArticleApiDto>(this.articlesUrl, fd);
  }

  // --------------------
  // REVIEW
  // --------------------
  getPending(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(`${this.reviewUrl}/articles/pending`);
  }

  accept(id: number): Observable<void> {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/accept`, {});
  }

  reject(id: number): Observable<void> {
    return this.http.patch<void>(`${this.reviewUrl}/articles/${id}/reject`, {});
  }

  // --------------------
  // WRITER
  // --------------------
  getMine(): Observable<ArticleApiDto[]> {
    return this.http.get<ArticleApiDto[]>(`${this.articlesUrl}/mine`);
  }

  getWriterArticleById(id: number): Observable<ArticleApiDto> {
    return this.http.get<ArticleApiDto>(`${this.articlesUrl}/mine/${id}`);
  }

  updateWriter(
    id: number,
    payload: any
  ): Observable<ArticleApiDto> {
    const fd = new FormData();

    if (payload.title != null) fd.append('title', String(payload.title));
    if (payload.subtitle != null) fd.append('subtitle', String(payload.subtitle));
    if (payload.body != null) fd.append('body', String(payload.body));

    // categoria: deve diventare category.id
    if (payload.categoryId != null) fd.append('category.id', String(payload.categoryId));

    return this.http.put<ArticleApiDto>(`${this.articlesUrl}/mine/${id}`, fd);
  }

  // --------------------
  // DELETE articolo
  // --------------------
  // compatibilità: i component chiamano "delete(id)"
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.articlesUrl}/${id}`);
  }

  // --------------------
  // IMMAGINI articolo
  // --------------------
  getImages(articleId: number): Observable<ImageApiDto[]> {
    return this.http.get<ImageApiDto[]>(`${this.articlesUrl}/${articleId}/images`);
  }

  uploadImage(articleId: number, file: File): Observable<ImageApiDto> {
    const fd = new FormData();
    fd.append('file', file);
    return this.http.post<ImageApiDto>(`${this.articlesUrl}/${articleId}/images`, fd);
  }

  uploadImages(articleId: number, files: File[]): Observable<ImageApiDto[]> {
    if (!files?.length) return of([]);
    return forkJoin(files.map((f) => this.uploadImage(articleId, f)));
  }

  deleteImage(imageId: number): Observable<void> {
    return this.http.delete<void>(`${this.imagesUrl}/${imageId}`);
  }

  private toIsoDate(v: string): string {
    if (/^\d{4}-\d{2}-\d{2}$/.test(v)) return v;

    const m = v.match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
    if (!m) return v;

    const [, dd, mm, yyyy] = m;
    return `${yyyy}-${mm}-${dd}`;
  }

  // --------------------
  // helper: FormData articolo
  // --------------------
  private toFormData(payload: any, file: File | null): FormData {
    const fd = new FormData();

    if (payload.title != null) fd.append('title', String(payload.title));
    if (payload.subtitle != null) fd.append('subtitle', String(payload.subtitle));
    if (payload.body != null) fd.append('body', String(payload.body));
    if (payload.publishDate != null) fd.append('publishDate', String(payload.publishDate));
    if (payload.categoryId != null) fd.append('category.id', String(payload.categoryId));

    if (file) fd.append('file', file);

    return fd;
  }
}