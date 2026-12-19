import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { AssignedClientsPanelComponent } from './assigned-clients-panel.component';

const PROGRAMS = `${apiUrl('/gyms/gym-a/programs')}?limit=100`;
const CLIENTS = `${apiUrl('/gyms/gym-a/clients')}?limit=100`;
const CLONE = apiUrl('/gyms/gym-a/programs/t1/clone');
const CHRIS = { id: 'c1', user: { full_name: 'Chris Client' } };
const DANA = { id: 'c2', user: { full_name: 'Dana Client' } };
const COPY = {
  id: 'x1',
  cloned_from: 't1',
  is_template: false,
  client_id: 'c1',
  status: 'draft',
  name: 'Push Pull',
};

describe('AssignedClientsPanelComponent', () => {
  let fixture: ComponentFixture<AssignedClientsPanelComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AssignedClientsPanelComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AssignedClientsPanelComponent);
    fixture.componentRef.setInput('templateId', 't1');
    fixture.detectChanges();
  });

  function respond(programs: unknown[], clients: unknown[] = [CHRIS, DANA]) {
    controller.expectOne(PROGRAMS).flush({ data: programs });
    controller.expectOne(CLIENTS).flush({ data: clients });
    fixture.detectChanges();
  }

  it('shows loading, then the clients who have a copy of this template only', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respond([
      COPY,
      { ...COPY, id: 'x2', cloned_from: 'other', client_id: 'c2' },
      { id: 't1', is_template: true },
    ]);

    const rows = el().querySelectorAll('[data-testid="copy"]');
    expect(rows.length).toBe(1);
    expect(rows[0].textContent).toContain('Chris Client');
    expect(rows[0].querySelector('a')?.getAttribute('href')).toBe('/programs/x1');
  });

  it('shows the empty state', () => {
    respond([]);
    expect(el().textContent).toContain('No client has this template yet.');
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(PROGRAMS).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    (el().querySelector('[data-testid="retry"]') as HTMLElement).click();
    controller.expectOne(PROGRAMS).flush({ data: [] });
    // the clients call of the failed attempt was cancelled; only the new one is answered
    controller
      .match(CLIENTS)
      .filter((request) => !request.cancelled)
      .forEach((request) => request.flush({ data: [] }));
    fixture.detectChanges();
    expect(el().textContent).toContain('No client has this template yet.');
  });

  it('offers only clients who do not have a copy yet', () => {
    respond([COPY]);

    expect(fixture.componentInstance.available().map((c) => c.id)).toEqual(['c2']);
    expect(el().querySelectorAll('option').length).toBe(2);
  });

  it('assigns a copy, confirms and reloads', () => {
    respond([]);
    fixture.componentInstance.selected.set('c2');
    fixture.detectChanges();

    submit();

    const request = controller.expectOne(CLONE);
    expect(request.request.body).toEqual({ client_id: 'c2' });
    request.flush({ ...COPY, id: 'x9', client_id: 'c2' });
    respond([{ ...COPY, id: 'x9', client_id: 'c2' }]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'copied as a draft',
    );
    expect(fixture.componentInstance.selected()).toBe('');
  });

  it('tells the coach when the client still needs clearance, and keeps the choice', () => {
    respond([]);
    fixture.componentInstance.selected.set('c2');
    fixture.detectChanges();

    submit();
    controller.expectOne(CLONE).flush(
      {
        errors: [
          {
            field: 'client_id',
            message: "This client needs a doctor's clearance before they can get a program.",
          },
        ],
      },
      { status: 422, statusText: 'Unprocessable' },
    );
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain('clearance');
    expect(fixture.componentInstance.selected()).toBe('c2');
  });

  it('does nothing when no client is chosen', () => {
    respond([]);

    fixture.componentInstance.assign();

    controller.expectNone(CLONE);
  });
});
