import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { PublicProfileDto } from '../models/public-profile';

@Injectable({ providedIn: 'root' })
export class UsersService {
  private baseUrl = `${environment.apiBaseUrl}/api/users`;

  constructor(private http: HttpClient) {}

  getPublicProfile(handle: string): Observable<PublicProfileDto> {
    return this.http.get<PublicProfileDto>(`${this.baseUrl}/${encodeURIComponent(handle)}`);
  }
}
