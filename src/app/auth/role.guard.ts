import { CanActivateFn, ActivatedRouteSnapshot, RouterStateSnapshot, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';

type Role = 'ADMIN' | 'WRITER' | 'REVISOR';

export const roleGuard =
  (...rolesFromFactory: Role[]): CanActivateFn =>
  (route: ActivatedRouteSnapshot, _state: RouterStateSnapshot) => {
    const auth = inject(AuthService);
    const router = inject(Router);

    if (!auth.isLoggedIn()) {
      router.navigateByUrl('/login');
      return false;
    }

    const rolesFromData = (route.data?.['roles'] as Role[] | undefined) ?? [];
    const roles = rolesFromFactory.length ? rolesFromFactory : rolesFromData;

    if (!roles.length) return true;

    const allowed = roles.some(r => auth.hasRole(r));
    if (allowed) return true;

    router.navigateByUrl('/');
    return false;
  };
