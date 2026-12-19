import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ExerciseFormComponent } from './exercise-form.component';

const BASE = apiUrl('/gyms/gym-a/exercises');
const MUSCLES = [
  { id: 1, code: 'chest', name: 'Chest', muscle_group: 'chest' },
  { id: 2, code: 'triceps', name: 'Triceps', muscle_group: 'arms' },
];
const EXISTING = {
  id: 'o1',
  name: 'My press',
  category: 'strength',
  movement_pattern: 'push',
  difficulty: 'intermediate',
  logging_type: 'weight_reps',
  is_unilateral: false,
  instructions: 'Brace',
  video_url: null,
  muscles: [
    { muscle_id: 1, role: 'primary' },
    { muscle_id: 2, role: 'secondary' },
  ],
  equipment_ids: [7],
  contraindications: [{ body_region: 'shoulder', note: 'Careful' }],
};

describe('ExerciseFormComponent', () => {
  let fixture: ComponentFixture<ExerciseFormComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ExerciseFormComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ExerciseFormComponent);
  });

  function open(existing: unknown = null) {
    fixture.componentRef.setInput('exercise', existing);
    fixture.detectChanges();
    controller.expectOne(apiUrl('/muscles?limit=100')).flush({ data: MUSCLES });
    controller
      .expectOne(apiUrl('/equipment?limit=100'))
      .flush({ data: [{ id: 7, code: 'barbell', name: 'Barbell' }] });
    fixture.detectChanges();
  }

  it('will not submit without a name and a primary muscle', () => {
    open();

    submit();

    controller.expectNone(BASE);
    expect(el().textContent).toContain('Enter a name.');
    expect(el().textContent).toContain('at least one primary muscle');
  });

  it('creates an exercise with its muscles, equipment and contraindications', () => {
    open();
    const name = el().querySelector('[formcontrolname="name"]') as HTMLInputElement;
    name.value = '  Floor press ';
    name.dispatchEvent(new Event('input'));
    fixture.componentInstance.form.patchValue({
      primary: ['1'],
      secondary: ['1', '2'],
      equipment: ['7'],
    });
    fixture.componentInstance.toggleRegion('shoulder', true);

    submit();

    const request = controller.expectOne(BASE);
    expect(request.request.method).toBe('POST');
    expect(request.request.body.name).toBe('Floor press');
    expect(request.request.body.muscles).toEqual([
      { muscle_id: 1, role: 'primary' },
      { muscle_id: 2, role: 'secondary' },
    ]);
    expect(request.request.body.equipment_ids).toEqual([7]);
    expect(request.request.body.contraindications).toEqual([
      { body_region: 'shoulder', note: null },
    ]);
    let saved: unknown;
    fixture.componentInstance.saved.subscribe((e) => (saved = e));
    request.flush({ id: 'n1' });
    expect(saved).toEqual({ id: 'n1' });
  });

  it('keeps what was typed and explains a duplicate name', () => {
    open();
    fixture.componentInstance.form.patchValue({ name: 'Floor press', primary: ['1'] });

    submit();
    controller.expectOne(BASE).flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain(
      'already has an exercise',
    );
    expect(fixture.componentInstance.form.getRawValue().name).toBe('Floor press');
  });

  it('fills the form from an existing exercise and saves with a PATCH, keeping the notes', () => {
    open(EXISTING);
    expect(fixture.componentInstance.form.getRawValue().name).toBe('My press');
    expect(fixture.componentInstance.form.getRawValue().primary).toEqual(['1']);
    expect(fixture.componentInstance.avoid()).toEqual(['shoulder']);
    fixture.componentInstance.form.patchValue({ difficulty: 'advanced' });

    submit();

    const request = controller.expectOne(`${BASE}/o1`);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body.difficulty).toBe('advanced');
    expect(request.request.body.contraindications).toEqual([
      { body_region: 'shoulder', note: 'Careful' },
    ]);
    request.flush(EXISTING);
  });

  it('can untick a region and cancel', () => {
    open(EXISTING);
    fixture.componentInstance.toggleRegion('shoulder', false);
    expect(fixture.componentInstance.avoid()).toEqual([]);
    let cancelled = false;
    fixture.componentInstance.cancelled.subscribe(() => (cancelled = true));

    (
      Array.from(el().querySelectorAll('button')).find((b) =>
        b.textContent?.includes('Cancel'),
      ) as HTMLElement
    ).click();

    expect(cancelled).toBeTrue();
  });
});
