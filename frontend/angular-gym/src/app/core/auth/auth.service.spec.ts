import { TestBed } from '@angular/core/testing';
import { OAuthService } from 'angular-oauth2-oidc';
import { AuthService } from './auth.service';

function tokenWith(claims: object): string {
  const encode = (value: object) => btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${encode({ alg: 'RS256' })}.${encode(claims)}.signature`;
}

const inOneHour = () => Math.floor(Date.now() / 1000) + 3600;

describe('AuthService', () => {
  let token: string | null;
  const oauth = {
    getAccessToken: () => token,
    initCodeFlow: jasmine.createSpy('initCodeFlow'),
    logOut: jasmine.createSpy('logOut'),
  };

  beforeEach(() => {
    token = null;
    oauth.initCodeFlow.calls.reset();
    oauth.logOut.calls.reset();
    TestBed.configureTestingModule({ providers: [{ provide: OAuthService, useValue: oauth }] });
  });

  it('is signed out without a token', () => {
    const auth = TestBed.inject(AuthService);
    expect(auth.isSignedIn()).toBeFalse();
    expect(auth.roles()).toEqual([]);
    expect(auth.accessToken()).toBeNull();
    expect(auth.activeGymId()).toBeNull();
  });

  it('reads roles and gym ids from a valid token', () => {
    token = tokenWith({ exp: inOneHour(), realm_access: { roles: ['trainer'] }, gym_ids: ['gym-a'] });
    const auth = TestBed.inject(AuthService);

    expect(auth.isSignedIn()).toBeTrue();
    expect(auth.roles()).toEqual(['trainer']);
    expect(auth.gymIds()).toEqual(['gym-a']);
    expect(auth.hasAnyRole(['gym_admin', 'trainer'])).toBeTrue();
    expect(auth.hasAnyRole(['client'])).toBeFalse();
    expect(auth.activeGymId()).toBe('gym-a');
  });

  it('treats an expired token as signed out', () => {
    token = tokenWith({ exp: Math.floor(Date.now() / 1000) - 10, realm_access: { roles: ['trainer'] } });

    expect(TestBed.inject(AuthService).isSignedIn()).toBeFalse();
  });

  it('survives a garbled token', () => {
    token = 'not.a.jwt';
    const auth = TestBed.inject(AuthService);

    expect(auth.isSignedIn()).toBeFalse();
    expect(auth.roles()).toEqual([]);
  });

  it('starts the sign-in and sign-out flows', () => {
    const auth = TestBed.inject(AuthService);
    auth.signIn();
    auth.signOut();

    expect(oauth.initCodeFlow).toHaveBeenCalled();
    expect(oauth.logOut).toHaveBeenCalled();
  });
});
