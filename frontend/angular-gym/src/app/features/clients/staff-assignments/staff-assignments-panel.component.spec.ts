import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { StaffAssignmentsPanelComponent } from './staff-assignments-panel.component';

const STAFF = apiUrl('/gyms/gym-a/clients/c1/staff');
const MEMBERS = apiUrl('/gyms/gym-a/members?limit=100');
const TOM = { id: 'm1', role: 'trainer', status: 'active', user: { full_name: 'Tom Trainer' } };
const NINA = {
  id: 'm2',
  role: 'nutritionist',
  status: 'active',
  user: { full_name: 'Nina Nutri' },
};
const OPEN = {
  id: 'a1',
  staff_membership_id: 'm1',
  assignment_role: 'trainer',
  starts_on: '2026-01-01',
  ends_on: null,
};
const ENDED = {
  id: 'a2',
  staff_membership_id: 'm2',
  assignment_role: 'nutritionist',
  starts_on: '2026-01-01',
  ends_on: '2026-02-01',
};

describe('StaffAssignmentsPanelComponent', () => {
  let fixture: ComponentFixture<StaffAssignmentsPanelComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;

  function create(admin: boolean) {
    TestBed.configureTestingModule({
      imports: [StaffAssignmentsPanelComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a', hasAnyRole: () => admin } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(StaffAssignmentsPanelComponent);
    fixture.componentRef.setInput('clientId', 'c1');
    fixture.detectChanges();
  }

  function respond(assignments: unknown[], members: unknown[] = [TOM, NINA]) {
    controller.expectOne(`${STAFF}?limit=100`).flush({ data: assignments });
    controller.expectOne(MEMBERS).flush({ data: members });
    fixture.detectChanges();
  }

  it('shows loading, then current and ended assignments with names', () => {
    create(false);
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respond([OPEN, ENDED]);

    const rows = el().querySelectorAll('[data-testid="assignment"]');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Tom Trainer');
    expect(rows[0].textContent).toContain('Current');
    expect(rows[1].textContent).toContain('Ended');
  });

  it('is read-only for people who are not gym admins', () => {
    create(false);
    respond([OPEN]);

    expect(el().querySelector('[data-testid="end"]')).toBeNull();
    expect(el().querySelector('form')).toBeNull();
  });

  it('shows the empty state', () => {
    create(false);
    respond([]);

    expect(el().textContent).toContain('No one is assigned yet.');
  });

  it('shows an inline error with Retry', () => {
    create(false);
    controller
      .expectOne(`${STAFF}?limit=100`)
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    (el().querySelector('[data-testid="retry"]') as HTMLElement).click();
    controller.expectOne(`${STAFF}?limit=100`).flush({ data: [] });
    // the members call of the failed attempt was cancelled; only the new one is answered
    controller
      .match(MEMBERS)
      .filter((request) => !request.cancelled)
      .forEach((request) => request.flush({ data: [] }));
    fixture.detectChanges();
    expect(el().textContent).toContain('No one is assigned yet.');
  });

  it('lets an admin assign a staff member using their role', async () => {
    create(true);
    respond([]);
    fixture.componentInstance.selected.set('m2');
    fixture.detectChanges();

    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    const request = controller.expectOne(STAFF);
    expect(request.request.body).toEqual({
      staff_membership_id: 'm2',
      assignment_role: 'nutritionist',
    });
    request.flush({ id: 'a3' });
    respond([OPEN]);
    expect(fixture.componentInstance.selected()).toBe('');
  });

  it('shows why an assignment failed and keeps the choice', () => {
    create(true);
    respond([]);
    fixture.componentInstance.selected.set('m1');

    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    controller.expectOne(STAFF).flush({}, { status: 422, statusText: 'Unprocessable' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
    expect(fixture.componentInstance.selected()).toBe('m1');
  });

  it('lets an admin end a current assignment', () => {
    create(true);
    respond([OPEN]);

    (el().querySelector('[data-testid="end"]') as HTMLElement).click();

    const request = controller.expectOne(`${STAFF}/a1`);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body.ends_on).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    request.flush({ ...OPEN, ends_on: '2026-12-19' });
    respond([{ ...OPEN, ends_on: '2026-12-19' }]);
  });

  it('says so when ending fails', () => {
    create(true);
    respond([OPEN]);

    (el().querySelector('[data-testid="end"]') as HTMLElement).click();
    controller.expectOne(`${STAFF}/a1`).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
  });
});
