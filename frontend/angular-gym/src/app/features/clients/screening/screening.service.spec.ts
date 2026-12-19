import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { ScreeningService } from './screening.service';

describe('ScreeningService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };
  let service: ScreeningService;
  const base = apiUrl('/gyms/gym-a/clients/c1/screenings');

  beforeEach(() => {
    auth = { activeGymId: () => 'gym-a' };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ScreeningService);
  });

  it('lists screenings', () => {
    let count = 0;
    service.list('c1').subscribe((rows) => (count = rows.length));
    controller.expectOne(`${base}?limit=25`).flush({ data: [{ id: 's1' }] });
    expect(count).toBe(1);
  });

  it('submits with a POST', () => {
    service
      .submit('c1', { answers: {}, signed_at: '2026-12-19T10:00:00Z', signed_name: 'Chris' })
      .subscribe();
    const request = controller.expectOne(base);
    expect(request.request.method).toBe('POST');
    expect(request.request.body.signed_name).toBe('Chris');
  });

  it('does nothing without an active gym', () => {
    auth.activeGymId = () => null;
    let done = false;
    service.list('c1').subscribe({ complete: () => (done = true) });
    controller.expectNone(base);
    expect(done).toBeTrue();
  });
});
