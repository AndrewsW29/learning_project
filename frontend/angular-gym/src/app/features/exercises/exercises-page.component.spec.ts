import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ExercisesPageComponent } from './exercises-page.component';

const BASE = apiUrl('/gyms/gym-a/exercises');
const PLATFORM = {
  id: 'p1',
  gym_id: null,
  name: 'Barbell bench press',
  movement_pattern: 'push',
  difficulty: 'beginner',
  muscles: [],
  equipment_ids: [],
  contraindications: [],
};
const OWN = {
  id: 'o1',
  gym_id: 'gym-a',
  name: 'My press',
  movement_pattern: 'push',
  difficulty: 'beginner',
  muscles: [{ muscle_id: 1, role: 'primary' }],
  equipment_ids: [],
  contraindications: [],
};

describe('ExercisesPageComponent', () => {
  let fixture: ComponentFixture<ExercisesPageComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const click = (id: string, index = 0) =>
    (el().querySelectorAll(`[data-testid="${id}"]`)[index] as HTMLElement).click();
  const isList = (r: { url: string; method: string }) => r.url === BASE && r.method === 'GET';

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ExercisesPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ExercisesPageComponent);
    fixture.detectChanges();
  });

  function respond(rows: unknown[]) {
    controller.expectOne(isList).flush({ data: rows });
    fixture.detectChanges();
  }

  it('shows loading, then exercises marked platform or gym', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respond([PLATFORM, OWN]);

    const rows = el().querySelectorAll('[data-testid="exercise"]');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Platform');
    expect(rows[1].textContent).toContain('Your gym');
  });

  it('offers edit and retire only on the gym exercises, and clone on all', () => {
    respond([PLATFORM, OWN]);

    expect(el().querySelectorAll('[data-testid="clone"]').length).toBe(2);
    expect(el().querySelectorAll('[data-testid="edit"]').length).toBe(1);
    expect(el().querySelectorAll('[data-testid="retire"]').length).toBe(1);
  });

  it('shows the empty state with a new exercise action', () => {
    respond([]);
    expect(el().textContent).toContain('No exercises match.');
    click('empty-action');
    fixture.detectChanges();
    expect(el().querySelector('form')).not.toBeNull();
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(isList).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    respond([]);
  });

  it('searches as you type', () => {
    respond([PLATFORM]);
    const input = el().querySelector('[data-testid="search"]') as HTMLInputElement;
    input.value = 'bench';
    input.dispatchEvent(new Event('input'));

    const request = controller.expectOne(isList);
    expect(request.request.params.get('q')).toBe('bench');
    request.flush({ data: [PLATFORM] });
  });

  it('clones a platform exercise and opens the copy for editing', () => {
    respond([PLATFORM]);

    click('clone');
    const request = controller.expectOne(`${BASE}/p1/clone`);
    expect(request.request.method).toBe('POST');
    request.flush({ ...OWN, id: 'c1', name: 'Barbell bench press (copy)' });
    respond([PLATFORM]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'Cloned as Barbell bench press (copy)',
    );
    expect(el().querySelector('form')).not.toBeNull();
  });

  it('says why a clone failed', () => {
    respond([PLATFORM]);

    click('clone');
    controller.expectOne(`${BASE}/p1/clone`).flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
  });

  it('retires a gym exercise and reloads', () => {
    respond([OWN]);

    click('retire');
    const request = controller.expectOne(`${BASE}/o1`);
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
    respond([]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'Past logs keep it',
    );
  });

  it('says so when retiring fails', () => {
    respond([OWN]);

    click('retire');
    controller.expectOne(`${BASE}/o1`).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
  });

  it('opens the edit form for a gym exercise and confirms after saving', () => {
    respond([OWN]);
    click('edit');
    fixture.detectChanges();
    expect(el().querySelector('form')?.getAttribute('aria-label')).toBe('Edit exercise');

    fixture.componentInstance.saved({ ...OWN, name: 'My press v2' } as never);
    respond([OWN]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'My press v2 was saved.',
    );
    expect(el().querySelector('form')).toBeNull();
  });
});
