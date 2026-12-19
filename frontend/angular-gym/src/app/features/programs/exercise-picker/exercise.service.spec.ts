import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { ExerciseService } from './exercise.service';

describe('ExerciseService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };
  let service: ExerciseService;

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
    service = TestBed.inject(ExerciseService);
  });

  it('searches with only the filters that are set', () => {
    let count = 0;
    service
      .search({ q: ' bench ', equipment: 'barbell', safeForClientId: 'c1' })
      .subscribe((rows) => (count = rows.length));

    const request = controller.expectOne((r) => r.url === apiUrl('/gyms/gym-a/exercises'));
    expect(request.request.params.get('q')).toBe('bench');
    expect(request.request.params.get('equipment')).toBe('barbell');
    expect(request.request.params.get('safe_for_client_id')).toBe('c1');
    request.flush({ data: [{ id: 'e1' }] });
    expect(count).toBe(1);

    service.search({}).subscribe();
    const plain = controller.expectOne((r) => r.url === apiUrl('/gyms/gym-a/exercises'));
    expect(plain.request.params.has('q')).toBeFalse();
    expect(plain.request.params.has('safe_for_client_id')).toBeFalse();
  });

  it('lists equipment', () => {
    let codes: string[] = [];
    service.equipment().subscribe((rows) => (codes = rows.map((r) => r.code)));
    controller
      .expectOne(apiUrl('/equipment?limit=100'))
      .flush({ data: [{ id: 1, code: 'barbell', name: 'Barbell' }] });
    expect(codes).toEqual(['barbell']);
  });

  it('keeps only the injuries that are not resolved', () => {
    let regions: string[] = [];
    service.activeInjuryRegions('c1').subscribe((r) => (regions = r));
    controller.expectOne(apiUrl('/gyms/gym-a/clients/c1/injuries?limit=100')).flush({
      data: [
        { body_region: 'shoulder', status: 'active' },
        { body_region: 'knee', status: 'resolved' },
        { body_region: 'elbow', status: 'recovering' },
      ],
    });
    expect(regions).toEqual(['shoulder', 'elbow']);
  });

  it('lists muscles', () => {
    let count = 0;
    service.muscles().subscribe((rows) => (count = rows.length));
    controller.expectOne(apiUrl('/muscles?limit=100')).flush({ data: [{ id: 1, code: 'chest' }] });
    expect(count).toBe(1);
  });

  it('creates, updates, retires and clones with the right verbs', () => {
    const base = apiUrl('/gyms/gym-a/exercises');
    service.create({ name: 'X' }).subscribe();
    expect(controller.expectOne(base).request.method).toBe('POST');
    service.update('e1', { difficulty: 'advanced' }).subscribe();
    const patch = controller.expectOne(`${base}/e1`);
    expect(patch.request.method).toBe('PATCH');
    expect(patch.request.body).toEqual({ difficulty: 'advanced' });
    service.retire('e1').subscribe();
    expect(controller.expectOne(`${base}/e1`).request.method).toBe('DELETE');
    service.clone('e1').subscribe();
    expect(controller.expectOne(`${base}/e1/clone`).request.body).toEqual({});
    service.clone('e1', 'Mine').subscribe();
    expect(controller.expectOne(`${base}/e1/clone`).request.body).toEqual({ name: 'Mine' });
  });

  it('does nothing without an active gym', () => {
    auth.activeGymId = () => null;
    let done = 0;
    service.search({}).subscribe({ complete: () => done++ });
    service.activeInjuryRegions('c1').subscribe({ complete: () => done++ });
    service.create({ name: 'X' }).subscribe({ complete: () => done++ });
    service.update('e', { name: 'X' }).subscribe({ complete: () => done++ });
    service.retire('e').subscribe({ complete: () => done++ });
    service.clone('e').subscribe({ complete: () => done++ });
    expect(done).toBe(6);
  });
});
