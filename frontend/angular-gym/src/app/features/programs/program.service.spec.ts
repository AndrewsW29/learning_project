import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ProgramService } from './program.service';

describe('ProgramService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };
  let service: ProgramService;
  const base = apiUrl('/gyms/gym-a/programs');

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
    service = TestBed.inject(ProgramService);
  });

  it('lists programs and unwraps the page', () => {
    let count = 0;
    service.list().subscribe((rows) => (count = rows.length));
    controller.expectOne(`${base}?limit=100`).flush({ data: [{ id: 'p1' }] });
    expect(count).toBe(1);
  });

  it('reads, creates and updates a program', () => {
    service.get('p1').subscribe();
    controller.expectOne(`${base}/p1`).flush({});
    service.create({ name: 'T', is_template: true }).subscribe();
    expect(controller.expectOne(base).request.method).toBe('POST');
    service.update('p1', { name: 'N' }).subscribe();
    const patch = controller.expectOne(`${base}/p1`);
    expect(patch.request.method).toBe('PATCH');
    expect(patch.request.body).toEqual({ name: 'N' });
  });

  it('replaces the days with a PUT that wraps them', () => {
    service.replaceDays('p1', [{ day_no: 1, label: 'Push' }]).subscribe();
    const put = controller.expectOne(`${base}/p1/days`);
    expect(put.request.method).toBe('PUT');
    expect(put.request.body).toEqual({ days: [{ day_no: 1, label: 'Push' }] });
  });

  it('clones with only the fields that are given', () => {
    service.clone('p1').subscribe();
    expect(controller.expectOne(`${base}/p1/clone`).request.body).toEqual({});
    service.clone('p1', { client_id: 'c1', name: 'Block 1' }).subscribe();
    const request = controller.expectOne(`${base}/p1/clone`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ client_id: 'c1', name: 'Block 1' });
  });

  it('does nothing without an active gym', () => {
    auth.activeGymId = () => null;
    let done = 0;
    service.list().subscribe({ complete: () => done++ });
    service.get('p').subscribe({ complete: () => done++ });
    service.create({ name: 'T' }).subscribe({ complete: () => done++ });
    service.update('p', { name: 'N' }).subscribe({ complete: () => done++ });
    service.replaceDays('p', []).subscribe({ complete: () => done++ });
    service.clone('p').subscribe({ complete: () => done++ });
    expect(done).toBe(6);
  });
});
