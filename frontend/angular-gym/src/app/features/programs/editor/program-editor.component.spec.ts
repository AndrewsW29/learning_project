import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { apiUrl } from '../../../core/api/api.config';
import { AuthService } from '../../../core/auth/auth.service';
import { NEW_LINE, ProgramEditorComponent } from './program-editor.component';

const PROGRAM_URL = apiUrl('/gyms/gym-a/programs/p1');
const DAYS_URL = `${PROGRAM_URL}/days`;
const BENCH_URL = apiUrl('/gyms/gym-a/exercises/e1');
const PROGRAM = {
  id: 'p1',
  name: 'Push Pull',
  client_id: null,
  status: 'draft',
  days: [
    {
      id: 'd1',
      week_no: 1,
      day_no: 1,
      label: 'Push A',
      exercises: [
        {
          id: 'l1',
          exercise_id: 'e1',
          position: 1,
          sets: 3,
          rep_min: 8,
          rep_max: 12,
          target_rir: 2,
          rest_sec: 90,
        },
      ],
    },
  ],
  weekly_volume: [
    {
      week_no: 1,
      muscle_id: 1,
      muscle_code: 'chest',
      muscle_name: 'Chest',
      sets: 12,
      status: 'ok',
    },
    {
      week_no: 1,
      muscle_id: 2,
      muscle_code: 'triceps',
      muscle_name: 'Triceps',
      sets: 6,
      status: 'low',
    },
  ],
};

describe('ProgramEditorComponent', () => {
  let fixture: ComponentFixture<ProgramEditorComponent>;
  let controller: HttpTestingController;
  let page: ProgramEditorComponent;
  const el = () => fixture.nativeElement as HTMLElement;
  const click = (id: string, index = 0) =>
    (el().querySelectorAll(`[data-testid="${id}"]`)[index] as HTMLElement).click();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProgramEditorComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: new Map([['id', 'p1']]) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ProgramEditorComponent);
    page = fixture.componentInstance;
    fixture.detectChanges();
  });

  function load(program: object = PROGRAM) {
    controller.expectOne(PROGRAM_URL).flush(program);
    const pending = controller.match(BENCH_URL);
    pending.forEach((r) => r.flush({ id: 'e1', name: 'Barbell bench press' }));
    fixture.detectChanges();
  }

  it('shows loading, then the days and lines with exercise names', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    load();

    expect(el().querySelector('h1')?.textContent).toContain('Push Pull');
    expect(el().querySelectorAll('[data-testid="day"]').length).toBe(1);
    expect(el().querySelector('[data-testid="line"]')?.textContent).toContain(
      'Barbell bench press',
    );
    expect(page.dirty()).toBeFalse();
  });

  it('shows the empty state for an unknown program and an error with Retry', () => {
    controller.expectOne(PROGRAM_URL).flush({}, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    expect(el().textContent).toContain('We could not find that program.');
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(PROGRAM_URL).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    load();
  });

  it('keeps the name "Exercise" when one cannot be looked up', () => {
    controller.expectOne(PROGRAM_URL).flush(PROGRAM);
    controller.expectOne(BENCH_URL).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="line"]')?.textContent).toContain('Exercise');
  });

  it('starts a new line at 3 sets of 8 to 12 at 2 RIR', () => {
    load();

    page.addLine(0, {
      exercise: { id: 'e2', name: 'Barbell row' } as never,
      addedAnyway: false,
      flaggedRegions: [],
    });
    fixture.detectChanges();

    expect(NEW_LINE).toEqual({ sets: 3, rep_min: 8, rep_max: 12, target_rir: 2 });
    expect(el().querySelectorAll('[data-testid="line"]').length).toBe(2);
    expect(page.dirty()).toBeTrue();
    expect(el().querySelector('[data-testid="dirty"]')).not.toBeNull();
  });

  it('edits days and lines, reorders, removes and tracks whether anything changed', () => {
    load();

    page.setDay(0, 'label', 'Push B');
    page.setLine(0, 0, 'sets', '5');
    page.setLine(0, 0, 'rep_min', '');
    expect(page.dirty()).toBeTrue();
    page.setLine(0, 0, 'rep_min', 8);
    page.setLine(0, 0, 'sets', 3);
    page.setDay(0, 'label', 'Push A');
    expect(page.dirty()).toBeFalse();

    page.addDay();
    page.addLine(1, {
      exercise: { id: 'e2', name: 'Row' } as never,
      addedAnyway: false,
      flaggedRegions: [],
    });
    page.addLine(1, {
      exercise: { id: 'e3', name: 'Curl' } as never,
      addedAnyway: false,
      flaggedRegions: [],
    });
    page.moveLine(1, 0, 1);
    expect(page.days()[1].lines.map((l) => l.name)).toEqual(['Curl', 'Row']);
    expect(page.days()[1].day_no).toBe(2);
    page.removeLine(1, 0);
    page.removeDay(1);
    expect(page.days().length).toBe(1);
    expect(page.dirty()).toBeFalse();
  });

  it('shows the weekly volume with text, a bar and a flag', () => {
    load();
    click('tab-volume');
    fixture.detectChanges();

    const rows = el().querySelectorAll('[data-testid="volume-row"]');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Chest');
    expect(rows[0].textContent).toContain('12 sets');
    expect(rows[0].textContent).toContain('On target');
    expect(rows[1].textContent).toContain('Low');
    expect(page.barWidth(PROGRAM.weekly_volume[0] as never)).toBe(48);
    expect(page.barWidth({ sets: 99 } as never)).toBe(100);
  });

  it('says the volume is out of date while there are unsaved changes', () => {
    load();
    page.setLine(0, 0, 'sets', 4);
    click('tab-volume');
    fixture.detectChanges();

    expect(el().textContent).toContain('Save to refresh');
  });

  it('saves the days with positions and refreshes the volume', async () => {
    load();
    page.setLine(0, 0, 'sets', 4);
    fixture.detectChanges();

    click('save');
    const request = controller.expectOne(DAYS_URL);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body.days[0].exercises[0]).toEqual(
      jasmine.objectContaining({
        exercise_id: 'e1',
        position: 1,
        sets: 4,
        rep_min: 8,
        rep_max: 12,
      }),
    );
    request.flush({
      ...PROGRAM,
      weekly_volume: [
        {
          week_no: 1,
          muscle_id: 1,
          muscle_code: 'chest',
          muscle_name: 'Chest',
          sets: 16,
          status: 'ok',
        },
      ],
    });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(page.dirty()).toBeFalse();
    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain('Saved');
    expect(page.volume()[0].sets).toBe(16);
  });

  it('keeps the edits and offers Retry when saving fails', async () => {
    load();
    page.setLine(0, 0, 'sets', 4);
    fixture.detectChanges();

    click('save');
    controller.expectOne(DAYS_URL).flush({}, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
    expect(page.dirty()).toBeTrue();
    expect(page.days()[0].lines[0].sets).toBe(4);

    click('retry-save');
    controller.expectOne(DAYS_URL).flush(PROGRAM);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="problem"]')).toBeNull();
  });

  it('shows what is wrong when the server rejects a line', async () => {
    load();
    page.setLine(0, 0, 'rep_min', 20);
    fixture.detectChanges();

    click('save');
    controller
      .expectOne(DAYS_URL)
      .flush(
        { errors: [{ field: 'days', message: 'Day 1: line 1: rep_min cannot be above rep_max.' }] },
        { status: 422, statusText: 'Unprocessable' },
      );
    await fixture.whenStable();
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain(
      'rep_min cannot be above rep_max',
    );
    expect(page.dirty()).toBeTrue();
  });

  it('lets people leave freely when nothing changed', async () => {
    load();
    expect(await page.confirmLeave()).toBeTrue();
    expect(el().querySelector('[data-testid="leave"]')).toBeNull();
  });

  it('asks what to do with unsaved edits and can keep editing', async () => {
    load();
    page.setLine(0, 0, 'sets', 4);

    const decision = page.confirmLeave();
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="leave"]')?.textContent).toContain('unsaved changes');
    click('leave-stay');

    expect(await decision).toBeFalse();
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="leave"]')).toBeNull();
    expect(page.dirty()).toBeTrue();
  });

  it('can discard the edits and leave', async () => {
    load();
    page.setLine(0, 0, 'sets', 4);

    const decision = page.confirmLeave();
    fixture.detectChanges();
    click('leave-discard');

    expect(await decision).toBeTrue();
  });

  it('can save and leave, but stays when the save fails', async () => {
    load();
    page.setLine(0, 0, 'sets', 4);

    const ok = page.confirmLeave();
    fixture.detectChanges();
    click('leave-save');
    controller.expectOne(DAYS_URL).flush(PROGRAM);
    expect(await ok).toBeTrue();

    page.setLine(0, 0, 'sets', 6);
    const stays = page.confirmLeave();
    fixture.detectChanges();
    click('leave-save');
    controller.expectOne(DAYS_URL).flush({}, { status: 500, statusText: 'Server Error' });
    expect(await stays).toBeFalse();
  });

  it('warns the browser before the tab closes with unsaved edits', () => {
    load();
    const event = new Event('beforeunload', { cancelable: true }) as BeforeUnloadEvent;

    page.warnBeforeClosing(event);
    expect(event.defaultPrevented).toBeFalse();
    page.setLine(0, 0, 'sets', 4);
    page.warnBeforeClosing(event);
    expect(event.defaultPrevented).toBeTrue();
  });

  it('shows the Assigned clients tab only on templates', () => {
    load({ ...PROGRAM, is_template: false });
    expect(el().querySelector('[data-testid="tab-clients"]')).toBeNull();
  });

  it('opens the assigned clients panel on a template', () => {
    load({ ...PROGRAM, is_template: true });

    click('tab-clients');
    fixture.detectChanges();

    expect(el().querySelector('app-assigned-clients-panel')).not.toBeNull();
    controller.match(() => true);
  });

  it('duplicates the program as a template and opens the copy', async () => {
    load();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    click('duplicate');
    await fixture.whenStable();
    const request = controller.expectOne(`${PROGRAM_URL}/clone`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush({ id: 'p2' });

    expect(navigate).toHaveBeenCalledWith(['/programs', 'p2']);
  });

  it('asks about unsaved edits before duplicating, and says so when duplicating fails', async () => {
    load();
    page.setLine(0, 0, 'sets', 4);
    fixture.detectChanges();

    click('duplicate');
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="leave"]')).not.toBeNull();
    click('leave-stay');
    await fixture.whenStable();
    controller.expectNone(`${PROGRAM_URL}/clone`);

    page.setLine(0, 0, 'sets', 3);
    fixture.detectChanges();
    click('duplicate');
    await fixture.whenStable();
    controller
      .expectOne(`${PROGRAM_URL}/clone`)
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
  });

  it('opens the exercise picker for a day', () => {
    load();

    click('add-exercise');
    fixture.detectChanges();

    expect(el().querySelector('app-exercise-picker')).not.toBeNull();
    controller.match(() => true);
  });
});
