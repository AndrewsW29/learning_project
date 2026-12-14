import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';
import { AuthService } from './auth.service';
import { roleGuard } from './role.guard';

describe('roleGuard', () => {
  const auth = {
    isSignedIn: jasmine.createSpy('isSignedIn'),
    hasAnyRole: jasmine.createSpy('hasAnyRole'),
    signIn: jasmine.createSpy('signIn'),
  };

  beforeEach(() => {
    auth.signIn.calls.reset();
    TestBed.configureTestingModule({ providers: [provideRouter([]), { provide: AuthService, useValue: auth }] });
  });

  const run = (...roles: string[]) =>
    TestBed.runInInjectionContext(() => roleGuard(...roles)({} as never, {} as never));

  it('lets a person with the role in', () => {
    auth.isSignedIn.and.returnValue(true);
    auth.hasAnyRole.and.returnValue(true);

    expect(run('trainer')).toBeTrue();
  });

  it('starts sign-in when nobody is signed in', () => {
    auth.isSignedIn.and.returnValue(false);

    expect(run('trainer')).toBeFalse();
    expect(auth.signIn).toHaveBeenCalled();
  });

  it('sends a signed-in person without the role to the forbidden page', () => {
    auth.isSignedIn.and.returnValue(true);
    auth.hasAnyRole.and.returnValue(false);

    const result = run('gym_admin');

    expect(result instanceof UrlTree).toBeTrue();
    expect(TestBed.inject(Router).serializeUrl(result as UrlTree)).toBe('/forbidden');
  });
});
