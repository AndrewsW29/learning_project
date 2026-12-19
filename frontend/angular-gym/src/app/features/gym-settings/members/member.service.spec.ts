import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { MemberService } from './member.service';

describe('MemberService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };
  const base = apiUrl('/gyms/gym-a/members');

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
  });

  it('lists staff and leaves clients out', () => {
    let result: { role: string }[] = [];
    TestBed.inject(MemberService)
      .list()
      .subscribe((members) => (result = members));

    controller
      .expectOne(`${base}?limit=100`)
      .flush({ data: [{ role: 'trainer' }, { role: 'client' }] });

    expect(result.map((m) => m.role)).toEqual(['trainer']);
  });

  it('invites with a POST', () => {
    TestBed.inject(MemberService)
      .invite({ role: 'trainer', email: 't@example.com', full_name: 'Tom' })
      .subscribe();

    const request = controller.expectOne(base);
    expect(request.request.method).toBe('POST');
    request.flush({});
  });

  it('deactivates with a PATCH', () => {
    TestBed.inject(MemberService).update('m1', { status: 'ended' }).subscribe();

    const request = controller.expectOne(`${base}/m1`);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'ended' });
    request.flush({});
  });

  it('does nothing without an active gym', () => {
    auth.activeGymId = () => null;
    let completed = false;

    TestBed.inject(MemberService)
      .list()
      .subscribe({ complete: () => (completed = true) });

    controller.expectNone(base);
    expect(completed).toBeTrue();
  });
});
