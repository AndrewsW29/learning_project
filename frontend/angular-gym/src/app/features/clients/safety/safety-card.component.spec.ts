import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { SafetyCardComponent } from './safety-card.component';

const BASE = apiUrl('/gyms/gym-a/clients/c1/screenings');
const LIST = `${BASE}?limit=25`;
const FLAGGED = { id: 's1', clearance_required: true, clearance_recorded_at: null };
const CLEARED = {
  id: 's1',
  clearance_required: true,
  clearance_recorded_at: '2026-12-02T09:00:00Z',
};
const CLEAN = { id: 's2', clearance_required: false, clearance_recorded_at: null };

describe('SafetyCardComponent', () => {
  let fixture: ComponentFixture<SafetyCardComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;

  function create(canRecord: boolean) {
    TestBed.configureTestingModule({
      imports: [SafetyCardComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: { activeGymId: () => 'gym-a', hasAnyRole: () => canRecord },
        },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SafetyCardComponent);
    fixture.componentRef.setInput('clientId', 'c1');
    fixture.detectChanges();
  }

  function respond(rows: unknown[]) {
    controller.expectOne(LIST).flush({ data: rows });
    fixture.detectChanges();
  }

  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  it('shows loading first', () => {
    create(true);
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respond([]);
  });

  it('shows the empty state when there is no screening', () => {
    create(true);
    respond([]);
    expect(el().textContent).toContain('No health screening yet.');
  });

  it('shows an inline error with Retry', () => {
    create(true);
    controller.expectOne(LIST).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    (el().querySelector('[data-testid="retry"]') as HTMLElement).click();
    respond([]);
  });

  it('shows a flag that cannot be dismissed while clearance is missing', () => {
    create(true);
    respond([FLAGGED]);

    expect(el().querySelector('[role="alert"]')?.textContent).toContain('Clearance needed');
    expect(el().textContent).not.toContain('Dismiss');
    expect(el().querySelector('[data-testid="request"]')).not.toBeNull();
  });

  it('tells people who cannot record clearance who to ask', () => {
    create(false);
    respond([FLAGGED]);

    expect(el().querySelector('[data-testid="request"]')).toBeNull();
    expect(el().textContent).toContain('Ask a trainer or gym admin');
  });

  it('shows no flag once cleared or when no clearance was needed', () => {
    create(true);
    respond([CLEARED]);
    expect(el().textContent).toContain('No safety flags');
  });

  it('shows no flag for a clean newest screening', () => {
    create(true);
    respond([CLEAN]);
    expect(el().textContent).toContain('No safety flags');
  });

  it('will not save without saying who cleared them', () => {
    create(true);
    respond([FLAGGED]);
    (el().querySelector('[data-testid="request"]') as HTMLElement).click();
    fixture.detectChanges();

    submit();

    controller.expectNone(`${BASE}/s1/clearance`);
    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain('who cleared');
  });

  it('records clearance, then the flag goes away', () => {
    create(true);
    respond([FLAGGED]);
    (el().querySelector('[data-testid="request"]') as HTMLElement).click();
    fixture.detectChanges();
    fixture.componentInstance.note.set('Dr Lee');
    fixture.detectChanges();

    submit();

    const request = controller.expectOne(`${BASE}/s1/clearance`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body.clearance_note).toBe('Dr Lee');
    expect(request.request.body.clearance_recorded_at).toMatch(/^\d{4}-\d{2}-\d{2}T/);
    request.flush(CLEARED);
    fixture.detectChanges();
    respond([CLEARED]);
    expect(el().textContent).toContain('No safety flags');
  });

  it('keeps the form and explains when saving fails', () => {
    create(true);
    respond([FLAGGED]);
    (el().querySelector('[data-testid="request"]') as HTMLElement).click();
    fixture.detectChanges();
    fixture.componentInstance.note.set('Dr Lee');

    submit();
    controller.expectOne(`${BASE}/s1/clearance`).flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain(
      'already recorded',
    );
    expect(fixture.componentInstance.note()).toBe('Dr Lee');
  });
});
