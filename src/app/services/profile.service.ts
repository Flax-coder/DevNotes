import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';

export type MeDto = {
  id: number;
  username: string;
  email: string;
  roles: string[];
};

export type UpdateMeRequest = {
  username: string;
  email: string;
  password?: string; // opzionale
};

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private baseUrl = `${environment.apiBaseUrl}/api/users/me`;

  constructor(private http: HttpClient) {}

  me(): Observable<MeDto> {
    return this.http.get<MeDto>(this.baseUrl);
  }

  update(payload: UpdateMeRequest) {
    return this.http.put<{ ok: boolean }>(this.baseUrl, payload);
  }

  deleteMe() {
    return this.http.delete<void>(this.baseUrl);
  }
}