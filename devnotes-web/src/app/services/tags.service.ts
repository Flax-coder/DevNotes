import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { TagUsage } from '../models/tag';
import { Page } from '../models/page';
import { ArticleApiDto } from '../models/article-api';

@Injectable({ providedIn: 'root' })
export class TagsService {
  private baseUrl = `${environment.apiBaseUrl}/api/tags`;

  constructor(private http: HttpClient) {}

  popular(limit = 10): Observable<TagUsage[]> {
    return this.http.get<TagUsage[]>(`${this.baseUrl}/popular`, { params: new HttpParams().set('limit', limit) });
  }

  /** Autocomplete: tag che iniziano con q. */
  suggest(q: string, limit = 8): Observable<TagUsage[]> {
    const params = new HttpParams().set('q', q).set('limit', limit);
    return this.http.get<TagUsage[]>(`${this.baseUrl}/suggest`, { params });
  }

  articles(tag: string, page = 0, size = 10): Observable<Page<ArticleApiDto>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<ArticleApiDto>>(`${this.baseUrl}/${encodeURIComponent(tag)}/articles`, { params });
  }
}
