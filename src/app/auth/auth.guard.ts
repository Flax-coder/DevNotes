import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = () => {
    const auth = inject(AuthService);
    const router = inject(Router);

    if (auth.isLoggedIn()) return true;

    // Sessione scaduta: chiudila e spiega all'utente perché deve rifare il login.
    if (auth.isSessionExpired()) {
        auth.logout();
        return router.createUrlTree(['/login'], { queryParams: { expired: 1 } });
    }

    return router.createUrlTree(['/login']);
};
