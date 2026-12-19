import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { StaffAssignmentService } from './staff-assignment.service';

describe('StaffAssignmentService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };
  let service: StaffAssignmentService;
  const base = apiUrl('/gyms/gym-a/clients/c1/staff');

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
    service = TestBed.inject(StaffAssignmentService);
  });

  it('lists the assignments', () => {
    let count = 0;
    service.list('c1').subscribe((rows) => (count = rows.length));
    controller.expectOne(`${base}?limit=100`).flush({ data: [{ id: 'a1' }] });
    expect(count).toBe(1);
  });

  it('assigns with a POST and ends with a PATCH', () => {
    service.assign('c1', { staff_membership_id: 'm1', assignment_role: 'trainer' }).subscribe();
    expect(controller.expectOne(base).request.method).toBe('POST');

    service.endOn('c1', 'a1', '2026-12-19').subscribe();
    const patch = controller.expectOne(`${base}/a1`);
    expect(patch.request.method).toBe('PATCH');
    expect(patch.request.body).toEqual({ ends_on: '2026-12-19' });
  });

  it('does nothing without an active gym', () => {
    auth.activeGymId = () => null;
    let done = false;
    service.list('c1').subscribe({ complete: () => (done = true) });
    controller.expectNone(base);
    expect(done).toBeTrue();
  });
});
