import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { ExerciseChoice, ExercisePickerComponent } from './exercise-picker.component';

const LIST = apiUrl('/gyms/gym-a/exercises');
const INJURIES = apiUrl('/gyms/gym-a/clients/c1/injuries?limit=100');
const BENCH = {
  id: 'e1',
  name: 'Barbell bench press',
  movement_pattern: 'push',
  difficulty: 'beginner',
  contraindications: [{ body_region: 'shoulder', note: 'Starter flag: coach to review' }],
};
const ROW = {
  id: 'e2',
  name: 'Barbell row',
  movement_pattern: 'pull',
  difficulty: 'intermediate',
  contraindications: [],
};

describe('ExercisePickerComponent', () => {
  let fixture: ComponentFixture<ExercisePickerComponent>;
  let controller: HttpTestingController;
  let picked: ExerciseChoice[];
  const el = () => fixture.nativeElement as HTMLElement;
  const click = (id: string) =>
    (el().querySelector(`[data-testid="${id}"]`) as HTMLElement).click();

  function create(clientId: string | null) {
    TestBed.configureTestingModule({
      imports: [ExercisePickerComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ExercisePickerComponent);
    fixture.componentRef.setInput('clientId', clientId);
    fixture.componentRef.setInput('clientName', 'Chris');
    picked = [];
    fixture.componentInstance.chosen.subscribe((choice) => picked.push(choice));
    fixture.detectChanges();
    controller
      .expectOne(apiUrl('/equipment?limit=100'))
      .flush({ data: [{ id: 1, code: 'barbell', name: 'Barbell' }] });
    if (clientId)
      controller
        .expectOne(INJURIES)
        .flush({ data: [{ body_region: 'shoulder', status: 'active' }] });
  }

  function list(
    rows: unknown[],
    predicate: (r: { params: { get(name: string): string | null } }) => boolean = () => true,
  ) {
    const request = controller.expectOne((r) => r.url === LIST && predicate(r));
    request.flush({ data: rows });
    fixture.detectChanges();
    return request.request.params;
  }

  it('shows loading, then exercises', () => {
    create(null);
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    list([BENCH, ROW]);

    expect(el().querySelectorAll('[data-testid="exercise"]').length).toBe(2);
  });

  it('shows the empty state and an error with Retry', () => {
    create(null);
    list([]);
    expect(el().textContent).toContain('No exercises match.');
  });

  it('shows an inline error with Retry', () => {
    create(null);
    controller
      .expectOne((r) => r.url === LIST)
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    list([ROW]);
  });

  it('asks the server to hide what the client should avoid, by default', () => {
    create('c1');
    const params = list([ROW]);

    expect(params.get('safe_for_client_id')).toBe('c1');
    expect(el().textContent).toContain('Hide exercises Chris should avoid');
  });

  it('shows everything with the reason when the hide toggle is off', async () => {
    create('c1');
    list([ROW]);
    await fixture.whenStable();
    click('hide');
    const params = list([BENCH, ROW]);

    expect(params.get('safe_for_client_id')).toBeNull();
    const rows = el().querySelectorAll('[data-testid="exercise"]');
    expect(rows[0].textContent).toContain('Avoid for Chris');
    expect(rows[0].querySelector('[data-testid="reason"]')?.textContent).toContain('shoulder');
    expect(rows[1].textContent).toContain('Safe for Chris');
  });

  it('adds a safe exercise straight away', () => {
    create('c1');
    list([ROW]);

    click('add');

    expect(picked).toEqual([{ exercise: ROW, addedAnyway: false, flaggedRegions: [] }] as never);
  });

  it('asks before adding an exercise that loads an injured area, and records the choice', async () => {
    create('c1');
    list([ROW]);
    await fixture.whenStable();
    click('hide');
    list([BENCH]);

    click('add');
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="confirm"]')?.textContent).toContain('Add it anyway?');
    expect(picked.length).toBe(0);

    click('add-anyway');
    expect(picked[0].addedAnyway).toBeTrue();
    expect(picked[0].flaggedRegions).toEqual(['shoulder']);
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="confirm"]')).toBeNull();
  });

  it('can keep a flagged exercise out', async () => {
    create('c1');
    list([ROW]);
    await fixture.whenStable();
    click('hide');
    list([BENCH]);
    click('add');
    fixture.detectChanges();

    click('keep-out');
    fixture.detectChanges();

    expect(picked.length).toBe(0);
    expect(el().querySelector('[data-testid="confirm"]')).toBeNull();
  });

  it('searches and filters by equipment', () => {
    create(null);
    list([ROW]);

    const search = el().querySelector('[data-testid="search"]') as HTMLInputElement;
    search.value = 'row';
    search.dispatchEvent(new Event('input'));
    expect(list([ROW]).get('q')).toBe('row');

    const select = el().querySelector('[data-testid="equipment"]') as HTMLSelectElement;
    select.value = select.options[1].value;
    select.dispatchEvent(new Event('change'));
    expect(list([ROW]).get('equipment')).toBe('barbell');
  });

  it('offers no hide toggle for a template with no client', () => {
    create(null);
    list([BENCH]);

    expect(el().querySelector('[data-testid="hide"]')).toBeNull();
    expect(el().textContent).not.toContain('Avoid for');
  });
});
