import { Injectable, inject } from '@angular/core';
import { OAuthService } from 'angular-oauth2-oidc';

interface TokenClaims {
  exp?: number;
  realm_access?: { roles?: string[] };
  gym_ids?: string[];
}

/** Who is signed in, read from the access token issued by the identity provider. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly oauth = inject(OAuthService);

  accessToken(): string | null {
    return this.oauth.getAccessToken() || null;
  }

  isSignedIn(): boolean {
    const exp = this.claims()?.exp;
    return exp !== undefined && exp * 1000 > Date.now();
  }

  roles(): string[] {
    return this.claims()?.realm_access?.roles ?? [];
  }

  gymIds(): string[] {
    return this.claims()?.gym_ids ?? [];
  }

  /** The gym the app works in. For now the first gym of the person; a gym picker comes with multi-gym support. */
  activeGymId(): string | null {
    return this.gymIds()[0] ?? null;
  }

  hasAnyRole(allowed: string[]): boolean {
    const mine = this.roles();
    return allowed.some((role) => mine.includes(role));
  }

  signIn(): void {
    this.oauth.initCodeFlow();
  }

  signOut(): void {
    this.oauth.logOut();
  }

  private claims(): TokenClaims | null {
    const token = this.accessToken();
    if (!token) return null;
    try {
      const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      return JSON.parse(atob(payload)) as TokenClaims;
    } catch {
      return null;
    }
  }
}
