import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';

export const roleGuard = (role: 'ADMIN' | 'WRITER' | 'REVISOR'): CanActivateFn => {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);

    if (auth.isLoggedIn() && auth.hasRole(role)) return true;

    router.navigateByUrl('/403');
    return false;
  };
};
