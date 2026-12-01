import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export type CareerRequestDto = {
  id: number;
  body: string;
  isChecked: boolean;
  user: { id: number; username: string; email: string };
  role: { id: number; name: string };
  createdAt?: string;
};

@Injectable({ providedIn: 'root' })
export class AdminMessagesService {
  constructor(private http: HttpClient) {}

  pending() {
    return this.http.get<CareerRequestDto[]>(
      `${environment.apiBaseUrl}/api/admin/career-requests/pending`
    );
  }

  pendingCount() {
    return this.http.get<number>(
      `${environment.apiBaseUrl}/api/admin/career-requests/pending-count`
    );
  }

  accept(id: number) {
    return this.http.post<void>(
      `${environment.apiBaseUrl}/api/admin/career-requests/${id}/accept`,
      {}
    );
  }

  reject(id: number) {
    return this.http.post<void>(
      `${environment.apiBaseUrl}/api/admin/career-requests/${id}/reject`,
      {}
    );
  }
}