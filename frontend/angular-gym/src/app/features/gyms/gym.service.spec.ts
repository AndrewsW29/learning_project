import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { GymService } from './gym.service';

describe('GymService', () => {
  let controller: HttpTestingController;
  let service: GymService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    service = TestBed.inject(GymService);
  });

  it('lists gyms and unwraps the page', () => {
    let result: unknown[] = [];
    service.list().subscribe((gyms) => (result = gyms));

    controller.expectOne(apiUrl('/gyms?limit=100')).flush({ data: [{ id: 'g1' }], pagination: {} });

    expect(result.length).toBe(1);
  });

  it('sends a trimmed, encoded search', () => {
    service.list('  iron works ').subscribe();

    controller.expectOne(apiUrl('/gyms?limit=100&q=iron%20works')).flush({ data: [] });
  });

  it('creates a gym with a POST', () => {
    service
      .create({ name: 'Iron Works', slug: 'iron-works', first_admin_email: 'ana@example.com' })
      .subscribe();

    const request = controller.expectOne(apiUrl('/gyms'));
    expect(request.request.method).toBe('POST');
    expect(request.request.body.slug).toBe('iron-works');
    request.flush({ id: 'g1' });
  });
});
