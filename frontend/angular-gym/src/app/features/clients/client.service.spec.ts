import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ClientService } from './client.service';

describe('ClientService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };
  let service: ClientService;
  const base = apiUrl('/gyms/gym-a/clients');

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
    service = TestBed.inject(ClientService);
  });

  it('lists clients and unwraps the page', () => {
    let count = 0;
    service.list().subscribe((clients) => (count = clients.length));
    controller.expectOne(`${base}?limit=100`).flush({ data: [{ id: 'c1' }] });
    expect(count).toBe(1);
  });

  it('sends a trimmed, encoded search', () => {
    service.list(' chris c ').subscribe();
    controller.expectOne(`${base}?limit=100&q=chris%20c`).flush({ data: [] });
  });

  it('reads, creates and updates one client', () => {
    service.get('c1').subscribe();
    controller.expectOne(`${base}/c1`).flush({});
    service
      .create({
        email: 'c@x.co',
        full_name: 'C',
        date_of_birth: '1990-01-01',
        sex_for_formulas: 'male',
        height_cm: 178,
      })
      .subscribe();
    expect(controller.expectOne(base).request.method).toBe('POST');
    service.update('c1', { height_cm: 180 }).subscribe();
    const patch = controller.expectOne(`${base}/c1`);
    expect(patch.request.method).toBe('PATCH');
    expect(patch.request.body).toEqual({ height_cm: 180 });
  });

  it('does nothing without an active gym', () => {
    auth.activeGymId = () => null;
    let done = false;
    service.list().subscribe({ complete: () => (done = true) });
    controller.expectNone(base);
    expect(done).toBeTrue();
  });
});
