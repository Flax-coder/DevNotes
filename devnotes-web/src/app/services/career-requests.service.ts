import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export type CreateCareerRequestPayload = {
  /** L'unico ruolo che si può chiedere: pubblicare possono già tutti. */
  roleName: 'MODERATOR';
  body: string;
};

@Injectable({ providedIn: 'root' })
export class CareerRequestsService {
  constructor(private http: HttpClient) {}

  create(payload: CreateCareerRequestPayload) {
    return this.http.post<void>(`${environment.apiBaseUrl}/api/career-requests`, payload);
  }
}