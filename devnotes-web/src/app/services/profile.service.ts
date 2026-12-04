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
  /** Nuova password (facoltativa). */
  password?: string;
  /** Password attuale: obbligatoria per cambiare email o password. */
  currentPassword?: string;
};

/**
 * emailChangePending: è partito il link di conferma alla nuova email, che per ora non cambia.
 * token: presente se è cambiata la password (le altre sessioni non valgono più, questa sì con il token nuovo).
 */
export type UpdateMeResponse = { ok: boolean; emailChangePending: boolean; token?: string };

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private baseUrl = `${environment.apiBaseUrl}/api/users/me`;

  constructor(private http: HttpClient) {}

  me(): Observable<MeDto> {
    return this.http.get<MeDto>(this.baseUrl);
  }

  update(payload: UpdateMeRequest) {
    return this.http.put<UpdateMeResponse>(this.baseUrl, payload);
  }

  /** Carica o sostituisce la foto profilo; risponde con il suo URL pubblico. */
  uploadAvatar(image: Blob) {
    const form = new FormData();
    form.append('file', image, 'avatar');
    return this.http.post<{ avatarUrl: string }>(`${this.baseUrl}/avatar`, form);
  }

  deleteAvatar() {
    return this.http.delete<void>(`${this.baseUrl}/avatar`);
  }

  deleteMe(currentPassword: string) {
    return this.http.delete<void>(this.baseUrl, { body: { currentPassword } });
  }
}
