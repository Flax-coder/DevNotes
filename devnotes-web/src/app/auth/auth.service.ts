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
  /** Handle pubblico dell'utente loggato (link a /u/{handle}). */
  handle?: string;
  /** Foto profilo dell'utente loggato, per l'avatar nell'header. */
  avatarUrl?: string;
  id?: number;
  /** Scadenza del token in millisecondi (dal campo "exp" del JWT). */
  expiresAt?: number;
};

/** Legge la scadenza ("exp", in secondi) dal payload del JWT. Il token non viene verificato: lo fa il server. */
function readTokenExpiry(token: string | null): number | undefined {
  if (!token) return undefined;
  try {
    const payload = token.split('.')[1];
    const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
    const exp = JSON.parse(json).exp;
    return typeof exp === 'number' ? exp * 1000 : undefined;
  } catch {
    return undefined;
  }
}

export type RegisterRequest = {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
};

const LS_KEY = 'devnotes_auth';

@Injectable({ providedIn: 'root' })
export class AuthService {
    private state$ = new BehaviorSubject<AuthState>(this.loadFromStorage());

    constructor(private http: HttpClient) {}


  /** handle facoltativo: se manca il server lo genera dal nome. */
  register(payload: { username: string; handle?: string; email: string; password: string }) {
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
            handle: res.handle || undefined,
            avatarUrl: res.avatarUrl || undefined,
            id: res.id ?? 0,
            expiresAt: readTokenExpiry(res.token),
          };
          this.state$.next(next);
          sessionStorage.setItem(LS_KEY, JSON.stringify(next));
        })
      );
  }

  /** Chiede l'email con il link per reimpostare la password (risposta uguale anche se l'email non esiste). */
  forgotPassword(email: string) {
    return this.http.post<void>(`${environment.apiBaseUrl}/api/auth/password/forgot`, { email });
  }

  /** Imposta la nuova password usando il token del link ricevuto per email. */
  resetPassword(token: string, password: string) {
    return this.http.post<void>(`${environment.apiBaseUrl}/api/auth/password/reset`, { token, password });
  }

  /** Apre il link di conferma: account attivato (VERIFIED) o nuova email applicata (EMAIL_CHANGED). */
  confirmEmail(token: string) {
    return this.http.post<{ result: 'VERIFIED' | 'EMAIL_CHANGED' }>(
      `${environment.apiBaseUrl}/api/auth/email/confirm`, { token });
  }

  /** Rimanda il link di conferma (risposta uguale anche se l'email non esiste o è già confermata). */
  resendConfirmation(email: string) {
    return this.http.post<void>(`${environment.apiBaseUrl}/api/auth/email/resend`, { email });
  }

  /** Chiude la sessione solo in questo browser (token scaduto o annullato, account eliminato...). */
  logout() {
      this.state$.next({ token: null, roles: [] });
      sessionStorage.removeItem(LS_KEY);
  }

  /**
   * Logout scelto dall'utente: il server annulla questo token (chi l'avesse copiato non può più usarlo),
   * gli altri dispositivi restano dentro. La sessione locale si chiude subito, senza aspettare il server.
   */
  signOut(): void {
    const token = this.getToken();
    this.logout();
    if (!token) return;
    this.http
      .post<void>(`${environment.apiBaseUrl}/api/users/me/logout`, null, {
        headers: { Authorization: `Bearer ${token}` },
      })
      .subscribe({ error: () => {} });   // token già scaduto o annullato: niente da fare
  }

  /** "Esci da tutti i dispositivi": il server annulla ogni sessione, compresa questa. */
  signOutEverywhere() {
    return this.http
      .post<void>(`${environment.apiBaseUrl}/api/users/me/logout-all`, null)
      .pipe(tap(() => this.logout()));
  }

  /** Dopo un cambio password il server annulla le altre sessioni e manda un token nuovo per questa. */
  replaceToken(token: string): void {
    const next: AuthState = { ...this.state$.value, token, expiresAt: readTokenExpiry(token) };
    this.state$.next(next);
    sessionStorage.setItem(LS_KEY, JSON.stringify(next));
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

  /** Loggato = c'è un token e non è ancora scaduto. */
  isLoggedIn(): boolean {
    return this.hasSession() && !this.isSessionExpired();
  }

  /** C'è un token salvato (anche se magari scaduto). */
  hasSession(): boolean {
    return !!this.state$.value.token;
  }

  /** C'è un token ma è scaduto: serve un nuovo login. */
  isSessionExpired(): boolean {
    const expiresAt = this.state$.value.expiresAt;
    return this.hasSession() && expiresAt !== undefined && Date.now() >= expiresAt;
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

      const token = parsed.token ?? null;

      return {
        token,
        roles: Array.isArray(parsed.roles) ? parsed.roles : [],
        email: parsed.email ?? undefined,
        fullname: parsed.fullname ?? undefined,
        handle: parsed.handle ?? undefined,
        avatarUrl: parsed.avatarUrl ?? undefined,
        id: parsed.id ?? undefined,
        expiresAt: readTokenExpiry(token),
      };
    } catch {
      return { token: null, roles: [] };
    }
  }

  getFullname(): string | undefined {
    return this.state$.value.fullname;
  }

  getHandle(): string | undefined {
    return this.state$.value.handle;
  }

  /** Dopo una modifica dal profilo: aggiorna nome e handle mostrati senza rifare il login. */
  updateIdentity(fullname: string, handle: string): void {
    const next: AuthState = { ...this.state$.value, fullname, handle };
    this.state$.next(next);
    sessionStorage.setItem(LS_KEY, JSON.stringify(next));
  }

  getAvatarUrl(): string | undefined {
    return this.state$.value.avatarUrl;
  }

  /** Dopo il caricamento o la rimozione della foto: aggiorna l'avatar nell'header. */
  updateAvatar(avatarUrl: string | null | undefined): void {
    const next: AuthState = { ...this.state$.value, avatarUrl: avatarUrl || undefined };
    this.state$.next(next);
    sessionStorage.setItem(LS_KEY, JSON.stringify(next));
  }

  getDisplayName(): string {
    return this.getFullname() || this.getUserEmail() || 'Account';
  }
}
