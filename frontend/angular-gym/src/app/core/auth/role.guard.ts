import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Lets in people who hold one of the roles; sends others to sign in or to the forbidden page. */
export const roleGuard =
  (...allowed: string[]): CanActivateFn =>
  () => {
    const auth = inject(AuthService);
    if (!auth.isSignedIn()) {
      auth.signIn();
      return false;
    }
    return auth.hasAnyRole(allowed) ? true : inject(Router).createUrlTree(['/forbidden']);
  };
