import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { PAR_Q_QUESTIONS } from './par-q-questions';
import { ScreeningFormComponent } from './screening-form.component';

const BASE = apiUrl('/gyms/gym-a/clients/c1/screenings');
const LIST = `${BASE}?limit=25`;
const FLAGGED = {
  id: 's1',
  signed_at: '2026-12-01T12:00:00Z',
  signed_name: 'Chris',
  clearance_required: true,
  clearance_recorded_at: null,
};
const CLEARED = { ...FLAGGED, id: 's2', clearance_recorded_at: '2026-12-02T09:00:00Z' };
const CLEAN = { ...FLAGGED, id: 's3', clearance_required: false };

describe('ScreeningFormComponent', () => {
  let fixture: ComponentFixture<ScreeningFormComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ScreeningFormComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ScreeningFormComponent);
    fixture.componentRef.setInput('clientId', 'c1');
    fixture.detectChanges();
  });

  function respond(rows: unknown[]) {
    controller.expectOne(LIST).flush({ data: rows });
    fixture.detectChanges();
  }

  function openForm() {
    (el().querySelector('[data-testid="start"]') as HTMLElement).click();
    fixture.detectChanges();
  }

  function answerAll(yesTo: string[] = []) {
    const page = fixture.componentInstance;
    PAR_Q_QUESTIONS.forEach((q) => page.answer(q.id, yesTo.includes(q.id)));
    page.signedName.set('Chris Client');
    fixture.detectChanges();
  }

  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  it('shows loading, then each screening with its clearance status', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respond([FLAGGED, CLEARED, CLEAN]);

    const rows = el().querySelectorAll('[data-testid="screening"]');
    expect(rows[0].textContent).toContain('Clearance needed');
    expect(rows[1].textContent).toContain('Cleared');
    expect(rows[2].textContent).toContain('No clearance needed');
  });

  it('shows the empty state and an error with Retry', () => {
    respond([]);
    expect(el().textContent).toContain('No screening yet.');
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(LIST).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    (el().querySelector('[data-testid="retry"]') as HTMLElement).click();
    respond([]);
  });

  it('asks all seven questions with yes and no', () => {
    respond([]);
    openForm();

    expect(el().querySelectorAll('fieldset').length).toBe(7);
    expect(el().querySelectorAll('input[type="radio"]').length).toBe(14);
  });

  it('will not save until every question is answered and signed', () => {
    respond([]);
    openForm();

    submit();
    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain(
      'Answer every question',
    );

    answerAll();
    fixture.componentInstance.signedName.set(' ');
    submit();
    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain('signed name');
    controller.expectNone(BASE);
  });

  it('saves a clean screening and says no clearance is needed', () => {
    respond([]);
    openForm();
    answerAll();

    submit();

    const request = controller.expectOne(BASE);
    expect(request.request.body.screening_type).toBe('par_q_plus');
    expect(request.request.body.signed_name).toBe('Chris Client');
    expect(Object.keys(request.request.body.answers).length).toBe(7);
    request.flush({ ...CLEAN });
    fixture.detectChanges();
    respond([CLEAN]);
    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'No clearance needed',
    );
  });

  it('says clearance is needed after a yes', () => {
    respond([]);
    openForm();
    answerAll(['q4_dizziness']);

    submit();

    const request = controller.expectOne(BASE);
    expect(request.request.body.answers.q4_dizziness).toBeTrue();
    request.flush(FLAGGED);
    fixture.detectChanges();
    respond([FLAGGED]);
    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain('needs a doctor');
  });

  it('keeps the answers when saving fails', () => {
    respond([]);
    openForm();
    answerAll(['q1_heart_condition']);

    submit();
    controller.expectOne(BASE).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
    expect(fixture.componentInstance.answers()['q1_heart_condition']).toBeTrue();
  });

  it('can be cancelled', () => {
    respond([]);
    openForm();

    fixture.componentInstance.cancel();
    fixture.detectChanges();

    expect(el().querySelector('form')).toBeNull();
  });
});
