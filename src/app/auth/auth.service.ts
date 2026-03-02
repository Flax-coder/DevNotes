import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthResponse, LoginRequest } from './auth.models';

type AuthState = {
  token: string | null;
  roles: string[];
  email?: string;
  fullname?: string;
  id?: number;
};

export type RegisterRequest = {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
};

const LS_KEY = 'chronicles_auth';

@Injectable({ providedIn: 'root' })
export class AuthService {
    private state$ = new BehaviorSubject<AuthState>(this.loadFromStorage());

    constructor(private http: HttpClient) {}


  register(payload: { username: string; email: string; password: string }) {
    return this.http.post(`${environment.apiBaseUrl}/api/auth/register`, payload);
  }

  login(payload: LoginRequest) {
    return this.http
      .post<AuthResponse>(`${environment.apiBaseUrl}/api/auth/login`, payload)
      .pipe(
        tap((res) => {
          const next: AuthState = {
            token: res.token,
            roles: res.roles ?? [],
            email: res.email ?? '',
            fullname: res.fullname ?? '',
            id: res.id ?? 0
          };
          this.state$.next(next);
          sessionStorage.setItem(LS_KEY, JSON.stringify(next));
        })
      );
  }

  logout() {
      this.state$.next({ token: null, roles: [] });
      sessionStorage.removeItem(LS_KEY);
  }

  getToken(): string | null {
      return this.state$.value.token;
  }

  hasRole(role: string): boolean {
      const r = role.startsWith('ROLE_') ? role : `ROLE_${role}`;
      return this.state$.value.roles.includes(r);
  }

  getRoles(): string[] {
    return this.state$.value.roles ?? [];
  }

  hasAnyRole(...roles: string[]): boolean {
    return roles.some((r) => this.hasRole(r));
  }

  isLoggedIn(): boolean {
    return !!this.state$.value.token;
  }

  getState() {
      return this.state$.asObservable();
  }

  getUserEmail(): string | undefined {
      return this.state$.value.email;
  }

  private loadFromStorage(): AuthState {
    try {
      const raw = sessionStorage.getItem(LS_KEY);
      if (!raw) return { token: null, roles: [] };

      const parsed = JSON.parse(raw);

      return {
        token: parsed.token ?? null,
        roles: Array.isArray(parsed.roles) ? parsed.roles : [],
        email: parsed.email ?? undefined,
        fullname: parsed.fullname ?? undefined,
        id: parsed.id ?? undefined,
      };
    } catch {
      return { token: null, roles: [] };
    }
  }

  getFullname(): string | undefined {
    return this.state$.value.fullname;
  }

  getDisplayName(): string {
    return this.getFullname() || this.getUserEmail() || 'Account';
  }
}
