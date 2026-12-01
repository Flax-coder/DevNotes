import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const isAuthCall = req.url.includes('/api/auth');
  const token = auth.getToken();

  // Un token già scaduto non lo alleghiamo: il server lo rifiuterebbe comunque.
  const request =
    token && !isAuthCall && !auth.isSessionExpired()
      ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : req;

  return next(request).pipe(
    catchError((err: unknown) => {
      // 401 mentre l'utente risultava loggato: token scaduto o non più valido
      // (es. utente eliminato). Chiudiamo la sessione e mandiamo al login.
      // Il 401 del login stesso (credenziali sbagliate) lo gestisce la pagina di login.
      if (err instanceof HttpErrorResponse && err.status === 401 && !isAuthCall && auth.hasSession()) {
        auth.logout();
        router.navigate(['/login'], { queryParams: { expired: 1 } });
      }
      return throwError(() => err);
    })
  );
};
