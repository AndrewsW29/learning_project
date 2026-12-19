import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { MembersPageComponent } from './members-page.component';

const BASE = apiUrl('/gyms/gym-a/members');
const TOM = {
  id: 'm1',
  role: 'trainer',
  status: 'invited',
  user: { full_name: 'Tom Trainer', email: 'tom@example.com' },
};
const ANA = {
  id: 'm2',
  role: 'gym_admin',
  status: 'active',
  user: { full_name: 'Ana Admin', email: 'ana@example.com' },
};

describe('MembersPageComponent', () => {
  let fixture: ComponentFixture<MembersPageComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const click = (testId: string) =>
    (el().querySelector(`[data-testid="${testId}"]`) as HTMLElement).click();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [MembersPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(MembersPageComponent);
    fixture.detectChanges();
  });

  function respondWith(members: unknown[]) {
    controller.expectOne(`${BASE}?limit=100`).flush({ data: members });
    fixture.detectChanges();
  }

  function fill(name: string, email: string) {
    click('invite');
    fixture.detectChanges();
    const set = (control: string, value: string) => {
      const input = el().querySelector(`[formcontrolname="${control}"]`) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    set('full_name', name);
    set('email', email);
    fixture.detectChanges();
  }

  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  it('shows loading first', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respondWith([]);
  });

  it('lists staff with role and an Invited chip', () => {
    respondWith([ANA, TOM]);

    const rows = el().querySelectorAll('[data-testid="member-row"]');
    expect(rows.length).toBe(2);
    expect(rows[1].textContent).toContain('Tom Trainer');
    expect(rows[1].textContent).toContain('Trainer');
    expect(rows[1].textContent).toContain('Invited');
  });

  it('shows the empty state with an invite action', () => {
    respondWith([]);

    expect(el().textContent).toContain('No staff yet.');
    click('empty-action');
    fixture.detectChanges();
    expect(el().querySelector('form')).not.toBeNull();
  });

  it('shows an inline error with Retry', () => {
    controller
      .expectOne(`${BASE}?limit=100`)
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    respondWith([]);
  });

  it('does not send an invalid invitation', () => {
    respondWith([ANA]);
    fill('', 'not-an-email');

    submit();

    controller.expectNone(BASE);
    expect(el().textContent).toContain('Enter their name.');
    expect(el().textContent).toContain('valid email');
  });

  it('invites, confirms and reloads the list', () => {
    respondWith([ANA]);
    fill('Tom Trainer', 'tom@example.com');

    submit();

    const request = controller.expectOne(BASE);
    expect(request.request.body).toEqual({
      role: 'trainer',
      email: 'tom@example.com',
      full_name: 'Tom Trainer',
    });
    request.flush(TOM);
    respondWith([ANA, TOM]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain('tom@example.com');
    expect(el().querySelector('form')).toBeNull();
  });

  it('tells the admin to edit when the person is already a member, and keeps the form', () => {
    respondWith([ANA]);
    fill('Tom Trainer', 'tom@example.com');

    submit();
    controller.expectOne(BASE).flush({ detail: 'x' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain(
      'already a member',
    );
    expect((el().querySelector('[formcontrolname="email"]') as HTMLInputElement).value).toBe(
      'tom@example.com',
    );
  });

  it('deactivates a member and reloads', () => {
    respondWith([TOM]);

    click('deactivate');
    const request = controller.expectOne(`${BASE}/m1`);
    expect(request.request.body).toEqual({ status: 'ended' });
    request.flush({ ...TOM, status: 'ended' });
    respondWith([{ ...TOM, status: 'ended' }]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'no longer has access',
    );
    expect(el().querySelector('[data-testid="deactivate"]')).toBeNull();
  });

  it('says so when deactivating fails', () => {
    respondWith([TOM]);

    click('deactivate');
    controller.expectOne(`${BASE}/m1`).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="action-problem"]')).not.toBeNull();
  });
});
