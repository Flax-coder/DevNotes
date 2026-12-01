import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { PublicProfileDto } from '../models/public-profile';
import { Page } from '../models/page';
import { FollowState, UserSummary } from '../models/user-summary';

@Injectable({ providedIn: 'root' })
export class UsersService {
  private baseUrl = `${environment.apiBaseUrl}/api/users`;

  constructor(private http: HttpClient) {}

  getPublicProfile(handle: string): Observable<PublicProfileDto> {
    return this.http.get<PublicProfileDto>(`${this.baseUrl}/${encodeURIComponent(handle)}`);
  }

  follow(handle: string): Observable<FollowState> {
    return this.http.post<FollowState>(`${this.baseUrl}/${encodeURIComponent(handle)}/follow`, {});
  }

  unfollow(handle: string): Observable<FollowState> {
    return this.http.delete<FollowState>(`${this.baseUrl}/${encodeURIComponent(handle)}/follow`);
  }

  /** kind: 'followers' (chi lo segue) oppure 'following' (chi segue). */
  getFollowList(handle: string, kind: 'followers' | 'following', page = 0, size = 20): Observable<Page<UserSummary>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<UserSummary>>(`${this.baseUrl}/${encodeURIComponent(handle)}/${kind}`, { params });
  }

  /** "Persone da seguire" (esclude te e chi segui già). */
  getSuggestions(limit = 5): Observable<UserSummary[]> {
    const params = new HttpParams().set('limit', limit);
    return this.http.get<UserSummary[]>(`${this.baseUrl}/suggestions`, { params });
  }
}
