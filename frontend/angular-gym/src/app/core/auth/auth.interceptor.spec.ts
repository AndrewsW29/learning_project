import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  const auth = { accessToken: jasmine.createSpy('accessToken'), signIn: jasmine.createSpy('signIn') };

  beforeEach(() => {
    auth.accessToken.and.returnValue('abc');
    auth.signIn.calls.reset();
    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: auth },
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  it('adds the bearer token to API calls', () => {
    http.get(`${environment.apiBaseUrl}/me`).subscribe();

    const request = controller.expectOne(`${environment.apiBaseUrl}/me`);
    expect(request.request.headers.get('Authorization')).toBe('Bearer abc');
  });

  it('never sends the token to another site', () => {
    http.get('https://other.example/x').subscribe();

    expect(controller.expectOne('https://other.example/x').request.headers.has('Authorization')).toBeFalse();
  });

  it('sends the user to sign in again on a 401 from the API', () => {
    http.get(`${environment.apiBaseUrl}/me`).subscribe({ error: () => undefined });

    controller.expectOne(`${environment.apiBaseUrl}/me`).flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(auth.signIn).toHaveBeenCalled();
  });

  it('does not restart sign-in for other errors', () => {
    http.get(`${environment.apiBaseUrl}/me`).subscribe({ error: () => undefined });

    controller.expectOne(`${environment.apiBaseUrl}/me`).flush(null, { status: 403, statusText: 'Forbidden' });

    expect(auth.signIn).not.toHaveBeenCalled();
  });
});
