import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, forkJoin, of } from 'rxjs';
import { environment } from '../../environments/environment';

import { ArticleApiDto } from '../models/article-api';
import { NoteType } from '../models/note-type';
import { ImageApiDto } from '../models/image-api';
import { Page } from '../models/page';

/** La data di pubblicazione la decide il server (giorno della creazione). */
export type CreateArticlePayload = {
  title: string;
  subtitle: string;
  body: string;
  noteType: NoteType;
  /** Tag già normalizzati (es. ["java", "spring-boot"]), massimo 5. */
  tags: string[];
};

/** Stato di un articolo: pubblicato subito, eventualmente nascosto da un moderatore. */
export type ArticleStatus = 'PUBLISHED' | 'HIDDEN';

@Injectable({ providedIn: 'root' })
export class ArticlesService {
  private articlesUrl = `${environment.apiBaseUrl}/api/articles`;
  private moderationUrl = `${environment.apiBaseUrl}/api/moderation/articles`;
  private imagesUrl = `${environment.apiBaseUrl}/api/images`;

  constructor(private http: HttpClient) {}

  /** Home: articoli pubblicati di tutti, una pagina alla volta. */
  getPage(page = 0, size = 10, type: NoteType | null = null): Observable<Page<ArticleApiDto>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (type) params = params.set('type', type);
    return this.http.get<Page<ArticleApiDto>>(this.articlesUrl, { params });
  }

  getById(id: number): Observable<ArticleApiDto> {
    return this.http.get<ArticleApiDto>(`${this.articlesUrl}/${id}`);
  }

  /** Ricerca tra titoli, autori e tag, una pagina alla volta. */
  search(q: string, page = 0, size = 10): Observable<Page<ArticleApiDto>> {
    const params = new HttpParams().set('q', q).set('page', page).set('size', size);
    return this.http.get<Page<ArticleApiDto>>(`${this.articlesUrl}/search`, { params });
  }

  createWithImages(payload: CreateArticlePayload, files: File[]) {
    const fd = new FormData();

    fd.append('title', payload.title);
    fd.append('subtitle', payload.subtitle);
    fd.append('body', payload.body);
    fd.append('noteType', payload.noteType);
    // "tagNames" (non "tags"): il backend riceve i tag come testo separato da virgole
    fd.append('tagNames', payload.tags.join(','));

    if (files?.length) {
      for (const f of files) {
        fd.append('file', f);
      }
    }

    return this.http.post<ArticleApiDto>(this.articlesUrl, fd);
  }

  /** Moderazione: articoli pubblicati o nascosti. */
  getForModeration(status: ArticleStatus): Observable<ArticleApiDto[]> {
    const params = new HttpParams().set('status', status);
    return this.http.get<ArticleApiDto[]>(this.moderationUrl, { params });
  }

  hide(id: number): Observable<ArticleApiDto> {
    return this.http.patch<ArticleApiDto>(`${this.moderationUrl}/${id}/hide`, {});
  }

  restore(id: number): Observable<ArticleApiDto> {
    return this.http.patch<ArticleApiDto>(`${this.moderationUrl}/${id}/restore`, {});
  }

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
    if (payload.noteType != null) fd.append('noteType', String(payload.noteType));
    // Lista vuota = togli tutti i tag; assente = lasciali come sono.
    if (Array.isArray(payload.tags)) fd.append('tagNames', payload.tags.join(','));

    return this.http.put<ArticleApiDto>(`${this.articlesUrl}/mine/${id}`, fd);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.articlesUrl}/${id}`);
  }

  /** Feed: i tuoi articoli e quelli di chi segui, una pagina alla volta. */
  getFeed(page = 0, size = 10): Observable<Page<ArticleApiDto>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<ArticleApiDto>>(`${this.articlesUrl}/feed`, { params });
  }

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
}