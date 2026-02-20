import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ArticleApi } from '../models/article-api';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class ArticlesService {
  private baseUrl = `${environment.apiBaseUrl}/api/articles`;

  constructor(private http: HttpClient) {}

  getAll(): Observable<ArticleApi[]> {
    return this.http.get<ArticleApi[]>(this.baseUrl);
  }

  getById(id: number): Observable<ArticleApi> {
    return this.http.get<ArticleApi>(`${this.baseUrl}/${id}`);
  }

  create(data: any) {
    return this.http.post('/api/articles', data);
  }

}
