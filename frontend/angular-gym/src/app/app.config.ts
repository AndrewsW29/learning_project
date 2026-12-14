import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, inject, provideAppInitializer, provideZoneChangeDetection } from '@angular/core';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { OAuthService, provideOAuthClient } from 'angular-oauth2-oidc';
import { environment } from '../environments/environment';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth.interceptor';
import { errorInterceptor } from './core/error/error.interceptor';

/** Reads the identity provider settings and finishes a sign-in redirect if there is one. */
function initSignIn(): Promise<unknown> {
  const oauth = inject(OAuthService);
  oauth.configure({
    issuer: environment.auth.issuer,
    clientId: environment.auth.clientId,
    redirectUri: window.location.origin + '/',
    responseType: 'code',
    scope: 'openid profile email',
    requireHttps: environment.production,
  });
  oauth.setupAutomaticSilentRefresh();
  return oauth.loadDiscoveryDocumentAndTryLogin();
}

export const appConfig: ApplicationConfig = {
  providers: [
    // errorInterceptor is outer, authInterceptor inner: the auth step sees the raw 401 before it becomes an AppError.
    provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
    provideOAuthClient(),
    provideAppInitializer(initSignIn),
    provideAnimations(),
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideRouter(routes),
  ],
};
