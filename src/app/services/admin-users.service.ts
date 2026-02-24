import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';

export type RoleName = 'ADMIN' | 'WRITER' | 'REVISOR' | 'USER';

export type AdminUserDto = {
  id: number;
  username: string;
  email: string;
  enabled?: boolean;
  roles: RoleName[];
  createdAt?: string;
};

export type UpdateUserRolesRequest = {
  roles: RoleName[];
};

export type UpdateUserEnabledRequest = {
  enabled: boolean;
};

@Injectable({ providedIn: 'root' })
export class AdminUsersService {
  private baseUrl = `${environment.apiBaseUrl}/api/admin/users`;

  constructor(private http: HttpClient) {}

  getUsers(opts?: { q?: string; page?: number; size?: number }): Observable<AdminUserDto[]> {
    let params = new HttpParams();
    if (opts?.q) params = params.set('q', opts.q);
    if (opts?.page !== undefined) params = params.set('page', String(opts.page));
    if (opts?.size !== undefined) params = params.set('size', String(opts.size));

    return this.http.get<AdminUserDto[]>(this.baseUrl, { params });
  }

  getUserById(userId: number): Observable<AdminUserDto> {
    return this.http.get<AdminUserDto>(`${this.baseUrl}/${userId}`);
  }

  updateUserRoles(userId: number, roles: RoleName[]): Observable<AdminUserDto> {
    const payload: UpdateUserRolesRequest = { roles };
    return this.http.put<AdminUserDto>(`${this.baseUrl}/${userId}/roles`, payload);
  }

  setUserEnabled(userId: number, enabled: boolean): Observable<AdminUserDto> {
    const payload: UpdateUserEnabledRequest = { enabled };
    return this.http.patch<AdminUserDto>(`${this.baseUrl}/${userId}/enabled`, payload);
  }

  deleteUser(userId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${userId}`);
  }
}