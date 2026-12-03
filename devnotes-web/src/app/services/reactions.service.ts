import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../environments/environment';
import { ReactionCount, ReactionType } from '../models/reaction';

/** Reazioni a un articolo. Aggiungere e togliere rispondono con il riepilogo aggiornato. */
@Injectable({ providedIn: 'root' })
export class ReactionsService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiBaseUrl}/api/articles`;

  list(articleId: number): Observable<ReactionCount[]> {
    return this.http.get<ReactionCount[]>(`${this.url}/${articleId}/reactions`);
  }

  add(articleId: number, type: ReactionType): Observable<ReactionCount[]> {
    return this.http.put<ReactionCount[]>(`${this.url}/${articleId}/reactions/${type}`, {});
  }

  remove(articleId: number, type: ReactionType): Observable<ReactionCount[]> {
    return this.http.delete<ReactionCount[]>(`${this.url}/${articleId}/reactions/${type}`);
  }
}
