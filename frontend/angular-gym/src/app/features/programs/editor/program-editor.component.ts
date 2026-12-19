import { Component, HostListener, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { LoadState } from '../../../core/state/load-state';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { AssignedClientsPanelComponent } from '../assign/assigned-clients-panel.component';
import {
  ExerciseChoice,
  ExercisePickerComponent,
} from '../exercise-picker/exercise-picker.component';
import { ExerciseService } from '../exercise-picker/exercise.service';
import {
  MuscleVolume,
  ProgramDayInput,
  ProgramService,
  ProgramWithVolume,
} from '../program.service';

/** The defaults a new exercise line starts with. */
export const NEW_LINE = { sets: 3, rep_min: 8, rep_max: 12, target_rir: 2 };

interface LineEdit {
  exercise_id: string;
  name: string;
  sets: number;
  rep_min: number | null;
  rep_max: number | null;
  target_rir: number | null;
  rest_sec: number | null;
}

interface DayEdit {
  week_no: number;
  day_no: number;
  label: string;
  lines: LineEdit[];
}

type Tab = 'workouts' | 'volume' | 'clients';

const BAR_FULL_SETS = 25;

/** Program editor (board: web-program): workouts and weekly volume. Unsaved edits are never lost silently. */
@Component({
  selector: 'app-program-editor',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    AssignedClientsPanelComponent,
    ExercisePickerComponent,
    StatusChipComponent,
    ViewStateComponent,
  ],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">
      <a routerLink="/programs">Programs</a> / {{ title() }}
    </nav>
    <div class="head">
      <h1>{{ title() }}</h1>
      @if (state().status === 'success') {
        <button
          type="button"
          data-testid="duplicate"
          [disabled]="duplicating()"
          (click)="duplicate()"
        >
          Duplicate
        </button>
      }
    </div>

    <app-view-state
      [state]="state()"
      emptyMessage="We could not find that program."
      (retry)="load()"
    >
      <div role="group" aria-label="Program sections" class="tabs">
        <button
          type="button"
          [attr.aria-pressed]="tab() === 'workouts'"
          data-testid="tab-workouts"
          (click)="tab.set('workouts')"
        >
          Workouts
        </button>
        <button
          type="button"
          [attr.aria-pressed]="tab() === 'volume'"
          data-testid="tab-volume"
          (click)="tab.set('volume')"
        >
          Weekly volume
        </button>
        @if (isTemplate()) {
          <button
            type="button"
            [attr.aria-pressed]="tab() === 'clients'"
            data-testid="tab-clients"
            (click)="tab.set('clients')"
          >
            Assigned clients
          </button>
        }
      </div>

      @if (tab() === 'workouts') {
        @for (day of days(); track $index; let i = $index) {
          <section class="card" [attr.aria-label]="'Day ' + (i + 1)" data-testid="day">
            <div class="day-head">
              <label
                >Label
                <input
                  [ngModel]="day.label"
                  (ngModelChange)="setDay(i, 'label', $event)"
                  name="label{{ i }}"
                  data-testid="label"
              /></label>
              <label>
                Day of week
                <select
                  [ngModel]="day.day_no"
                  (ngModelChange)="setDay(i, 'day_no', +$event)"
                  name="dayno{{ i }}"
                >
                  @for (n of dayNumbers; track n) {
                    <option [ngValue]="n">{{ n }}</option>
                  }
                </select>
              </label>
              <button type="button" data-testid="remove-day" (click)="removeDay(i)">
                Remove day<span class="sr"> {{ day.label }}</span>
              </button>
            </div>
            <table>
              <thead>
                <tr>
                  <th scope="col">Exercise</th>
                  <th scope="col">Sets</th>
                  <th scope="col">Reps</th>
                  <th scope="col">RIR</th>
                  <th scope="col">Rest (s)</th>
                  <th scope="col"><span class="sr">Actions</span></th>
                </tr>
              </thead>
              <tbody>
                @for (line of day.lines; track $index; let j = $index) {
                  <tr data-testid="line">
                    <td>{{ line.name }}</td>
                    <td>
                      <input
                        type="number"
                        min="1"
                        aria-label="Sets"
                        [ngModel]="line.sets"
                        (ngModelChange)="setLine(i, j, 'sets', $event)"
                        name="sets{{ i }}_{{ j }}"
                      />
                    </td>
                    <td class="reps">
                      <input
                        type="number"
                        min="1"
                        aria-label="Minimum reps"
                        [ngModel]="line.rep_min"
                        (ngModelChange)="setLine(i, j, 'rep_min', $event)"
                        name="min{{ i }}_{{ j }}"
                      />
                      –
                      <input
                        type="number"
                        min="1"
                        aria-label="Maximum reps"
                        [ngModel]="line.rep_max"
                        (ngModelChange)="setLine(i, j, 'rep_max', $event)"
                        name="max{{ i }}_{{ j }}"
                      />
                    </td>
                    <td>
                      <input
                        type="number"
                        min="0"
                        max="5"
                        step="0.5"
                        aria-label="Reps in reserve"
                        [ngModel]="line.target_rir"
                        (ngModelChange)="setLine(i, j, 'target_rir', $event)"
                        name="rir{{ i }}_{{ j }}"
                      />
                    </td>
                    <td>
                      <input
                        type="number"
                        min="0"
                        aria-label="Rest in seconds"
                        [ngModel]="line.rest_sec"
                        (ngModelChange)="setLine(i, j, 'rest_sec', $event)"
                        name="rest{{ i }}_{{ j }}"
                      />
                    </td>
                    <td class="actions">
                      <button
                        type="button"
                        data-testid="up"
                        [disabled]="j === 0"
                        (click)="moveLine(i, j, -1)"
                      >
                        Up<span class="sr"> {{ line.name }}</span>
                      </button>
                      <button
                        type="button"
                        data-testid="down"
                        [disabled]="j === day.lines.length - 1"
                        (click)="moveLine(i, j, 1)"
                      >
                        Down<span class="sr"> {{ line.name }}</span>
                      </button>
                      <button type="button" data-testid="remove-line" (click)="removeLine(i, j)">
                        Remove<span class="sr"> {{ line.name }}</span>
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            @if (pickerDay() === i) {
              <app-exercise-picker [clientId]="clientId()" (chosen)="addLine(i, $event)" />
              <button type="button" (click)="pickerDay.set(null)">Close picker</button>
            } @else {
              <button type="button" data-testid="add-exercise" (click)="pickerDay.set(i)">
                Add exercise
              </button>
            }
          </section>
        } @empty {
          <p class="hint">No days yet. Add the first workout.</p>
        }
        <button type="button" data-testid="add-day" (click)="addDay()">Add day</button>
      } @else if (tab() === 'volume') {
        <section class="card" aria-label="Weekly volume" data-testid="volume">
          @if (dirty()) {
            <p class="hint">You have unsaved changes. Save to refresh these numbers.</p>
          }
          @for (row of volume(); track row.week_no + '-' + row.muscle_id) {
            <div class="vrow" data-testid="volume-row">
              <span class="vname">Week {{ row.week_no }} · {{ row.muscle_name }}</span>
              <span class="bar" aria-hidden="true"
                ><span class="fill" [class]="row.status" [style.width.%]="barWidth(row)"></span
              ></span>
              <span class="vtext">{{ row.sets }} sets</span>
              <app-status-chip
                [kind]="row.status === 'ok' ? 'on-track' : 'attention'"
                [label]="statusText(row)"
              />
            </div>
          } @empty {
            <p class="hint">Add exercises to see the weekly sets for each muscle.</p>
          }
          <p class="hint">
            A secondary muscle counts half a set. Low or high never stops you saving.
          </p>
        </section>
      } @else {
        <app-assigned-clients-panel [templateId]="programId" />
      }

      <div class="savebar">
        <button
          type="button"
          class="primary"
          data-testid="save"
          [disabled]="saving() || !dirty()"
          (click)="save()"
        >
          Save
        </button>
        @if (dirty()) {
          <span class="hint" data-testid="dirty">Unsaved changes</span>
        }
        @if (notice()) {
          <span role="status" class="ok" data-testid="notice">{{ notice() }}</span>
        }
      </div>
      @if (problem()) {
        <div role="alert" class="error" data-testid="problem">
          <p>{{ problem() }}</p>
          @for (message of problemDetails(); track message) {
            <p class="detail">{{ message }}</p>
          }
          <button type="button" data-testid="retry-save" (click)="save()">Retry</button>
        </div>
      }
    </app-view-state>

    @if (leaving()) {
      <div class="leave" role="alertdialog" aria-labelledby="leave-title" data-testid="leave">
        <p id="leave-title">You have unsaved changes to this program.</p>
        <div class="actions">
          <button type="button" class="primary" data-testid="leave-save" (click)="leaveSave()">
            Save and leave
          </button>
          <button type="button" data-testid="leave-discard" (click)="leaveWith(true)">
            Discard changes
          </button>
          <button type="button" data-testid="leave-stay" (click)="leaveWith(false)">
            Keep editing
          </button>
        </div>
      </div>
    }
  `,
  styles: `
    .crumb {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .crumb a {
      color: var(--color-accent);
    }
    h1 {
      font: var(--text-large-title);
      color: var(--color-label);
      margin: 4px 0 12px;
    }
    .tabs {
      display: flex;
      background: #e5e5ea;
      border-radius: var(--radius-row);
      padding: 2px;
      max-width: 360px;
      margin-bottom: 12px;
    }
    .tabs button {
      flex: 1;
      min-height: 44px;
      border: 0;
      border-radius: 10px;
      background: transparent;
      font: var(--text-body);
      cursor: pointer;
    }
    .tabs button[aria-pressed='true'] {
      background: #fff;
      font-weight: 600;
    }
    .card {
      display: flex;
      flex-direction: column;
      gap: 12px;
      margin-bottom: 16px;
      padding: 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    .day-head {
      display: flex;
      gap: 12px;
      align-items: flex-end;
      flex-wrap: wrap;
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
    }
    input,
    select {
      min-height: 44px;
      padding: 0 8px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    table input {
      width: 72px;
      font-variant-numeric: tabular-nums;
    }
    table {
      width: 100%;
      border-collapse: collapse;
    }
    th {
      text-align: left;
      padding: 6px;
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    td {
      padding: 6px;
      border-top: 1px solid var(--color-separator);
      font: var(--text-subhead);
    }
    .reps {
      white-space: nowrap;
    }
    .actions {
      display: flex;
      gap: 6px;
      flex-wrap: wrap;
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
      margin: 0;
    }
    .sr {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
    .vrow {
      display: grid;
      grid-template-columns: 1fr 140px 80px auto;
      align-items: center;
      gap: 8px;
      font: var(--text-subhead);
    }
    .bar {
      display: block;
      height: 10px;
      background: #e5e5ea;
      border-radius: 5px;
      overflow: hidden;
    }
    .fill {
      display: block;
      height: 100%;
      background: var(--color-accent);
    }
    .fill.low,
    .fill.high {
      background: #ff9f0a;
    }
    .savebar {
      display: flex;
      align-items: center;
      gap: 12px;
      margin-top: 8px;
    }
    .ok {
      font: var(--text-footnote);
      color: #17692f;
    }
    .error {
      margin-top: 12px;
      padding: 12px;
      border: 1px solid #b3261e;
      border-radius: var(--radius-row);
      background: #fde4e2;
      max-width: 640px;
    }
    .error p {
      margin: 0 0 6px;
      font: var(--text-subhead);
      color: #111114;
    }
    .error .detail {
      font: var(--text-footnote);
    }
    .leave {
      position: fixed;
      inset: auto 24px 24px auto;
      max-width: 420px;
      padding: 16px;
      background: #fff;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-card);
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.15);
    }
    .leave p {
      margin: 0 0 12px;
      font: var(--text-subhead);
    }
    button {
      min-height: 44px;
      min-width: 44px;
      padding: 0 14px;
      border-radius: var(--radius-row);
      border: 1px solid var(--color-separator);
      background: #fff;
      font: var(--text-subhead);
      cursor: pointer;
    }
    button.primary {
      background: var(--color-accent);
      color: #fff;
      border: 0;
      font: var(--text-headline);
    }
    button:disabled {
      opacity: 0.5;
      cursor: default;
    }
    button:focus-visible,
    input:focus-visible,
    select:focus-visible,
    a:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ProgramEditorComponent implements OnInit {
  private readonly programs = inject(ProgramService);
  private readonly exercises = inject(ExerciseService);
  private readonly router = inject(Router);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';
  readonly programId = this.id;

  readonly dayNumbers = [1, 2, 3, 4, 5, 6, 7];
  readonly state = signal<LoadState<ProgramWithVolume>>({ status: 'loading' });
  readonly days = signal<DayEdit[]>([]);
  readonly volume = signal<MuscleVolume[]>([]);
  readonly tab = signal<Tab>('workouts');
  readonly pickerDay = signal<number | null>(null);
  readonly saving = signal(false);
  readonly duplicating = signal(false);
  readonly problem = signal('');
  readonly problemDetails = signal<string[]>([]);
  readonly notice = signal('');
  readonly leaving = signal<((ok: boolean) => void) | null>(null);
  private readonly savedSnapshot = signal('[]');

  title(): string {
    const state = this.state();
    return state.status === 'success' ? state.data.name : 'Program';
  }

  isTemplate(): boolean {
    const state = this.state();
    return state.status === 'success' && state.data.is_template;
  }

  /** Makes an independent copy as a new template (or, from a client's program, a template of it) and opens it. */
  async duplicate(): Promise<void> {
    if (!(await this.confirmLeave())) return;
    this.duplicating.set(true);
    this.problem.set('');
    this.programs.clone(this.id).subscribe({
      next: (copy) => {
        this.duplicating.set(false);
        void this.router.navigate(['/programs', copy.id]);
      },
      error: (error: unknown) => {
        this.duplicating.set(false);
        this.problem.set(toAppError(error).message);
      },
    });
  }

  clientId(): string | null {
    const state = this.state();
    return state.status === 'success' ? (state.data.client_id ?? null) : null;
  }

  dirty(): boolean {
    return JSON.stringify(this.payload()) !== this.savedSnapshot();
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.state.set({ status: 'loading' });
    this.programs.get(this.id).subscribe({
      next: (program) => this.open(program),
      error: (error: unknown) => {
        const failure = toAppError(error);
        this.state.set(
          failure.kind === 'not-found' ? { status: 'empty' } : { status: 'error', error: failure },
        );
      },
    });
  }

  private open(program: ProgramWithVolume): void {
    const ids = [
      ...new Set(
        (program.days ?? []).flatMap((d) => (d.exercises ?? []).map((l) => l.exercise_id)),
      ),
    ];
    const lookups = ids.length
      ? forkJoin(ids.map((id) => this.exercises.get(id).pipe(catchError(() => of(null)))))
      : of([]);
    lookups.subscribe((found) => {
      const names = new Map(found.filter((e) => !!e).map((e) => [e!.id, e!.name]));
      this.days.set(
        (program.days ?? []).map((d) => ({
          week_no: d.week_no ?? 1,
          day_no: d.day_no,
          label: d.label,
          lines: (d.exercises ?? []).map((l) => ({
            exercise_id: l.exercise_id,
            name: names.get(l.exercise_id) ?? 'Exercise',
            sets: l.sets,
            rep_min: l.rep_min ?? null,
            rep_max: l.rep_max ?? null,
            target_rir: l.target_rir ?? null,
            rest_sec: l.rest_sec ?? null,
          })),
        })),
      );
      this.volume.set(program.weekly_volume ?? []);
      this.savedSnapshot.set(JSON.stringify(this.payload()));
      this.state.set({ status: 'success', data: program });
    });
  }

  private payload(): ProgramDayInput[] {
    return this.days().map((d) => ({
      week_no: d.week_no,
      day_no: d.day_no,
      label: d.label,
      exercises: d.lines.map((l, index) => ({
        exercise_id: l.exercise_id,
        position: index + 1,
        sets: l.sets,
        rep_min: l.rep_min,
        rep_max: l.rep_max,
        target_rir: l.target_rir,
        rest_sec: l.rest_sec,
      })),
    }));
  }

  setDay(i: number, field: 'label' | 'day_no', value: string | number): void {
    this.days.update((days) =>
      days.map((d, index) => (index === i ? { ...d, [field]: value } : d)),
    );
  }

  setLine(
    i: number,
    j: number,
    field: 'sets' | 'rep_min' | 'rep_max' | 'target_rir' | 'rest_sec',
    value: unknown,
  ): void {
    const number = value === null || value === '' ? null : Number(value);
    this.days.update((days) =>
      days.map((d, di) =>
        di === i
          ? {
              ...d,
              lines: d.lines.map((l, li) =>
                li === j ? { ...l, [field]: field === 'sets' ? (number ?? 0) : number } : l,
              ),
            }
          : d,
      ),
    );
  }

  addDay(): void {
    const used = new Set(this.days().map((d) => d.day_no));
    const next = this.dayNumbers.find((n) => !used.has(n)) ?? 1;
    this.days.update((days) => [
      ...days,
      { week_no: 1, day_no: next, label: `Day ${days.length + 1}`, lines: [] },
    ]);
  }

  removeDay(i: number): void {
    this.days.update((days) => days.filter((_, index) => index !== i));
    this.pickerDay.set(null);
  }

  addLine(i: number, choice: ExerciseChoice): void {
    const line: LineEdit = {
      exercise_id: choice.exercise.id,
      name: choice.exercise.name,
      rest_sec: null,
      ...NEW_LINE,
    };
    this.days.update((days) =>
      days.map((d, index) => (index === i ? { ...d, lines: [...d.lines, line] } : d)),
    );
  }

  removeLine(i: number, j: number): void {
    this.days.update((days) =>
      days.map((d, index) =>
        index === i ? { ...d, lines: d.lines.filter((_, li) => li !== j) } : d,
      ),
    );
  }

  moveLine(i: number, j: number, by: number): void {
    this.days.update((days) =>
      days.map((d, index) => {
        if (index !== i) return d;
        const lines = [...d.lines];
        [lines[j], lines[j + by]] = [lines[j + by], lines[j]];
        return { ...d, lines };
      }),
    );
  }

  barWidth(row: MuscleVolume): number {
    return Math.min(100, (row.sets / BAR_FULL_SETS) * 100);
  }

  statusText(row: MuscleVolume): string {
    return row.status === 'ok' ? 'On target' : row.status === 'low' ? 'Low' : 'High';
  }

  /** Saves the days; on a failure the edits stay on screen and Retry sends them again. */
  save(): Promise<boolean> {
    this.saving.set(true);
    this.problem.set('');
    this.problemDetails.set([]);
    this.notice.set('');
    const sent = JSON.stringify(this.payload());
    return new Promise((resolve) => {
      this.programs.replaceDays(this.id, this.payload()).subscribe({
        next: (program) => {
          this.saving.set(false);
          this.volume.set(program.weekly_volume ?? []);
          this.savedSnapshot.set(sent);
          this.notice.set('Saved.');
          resolve(true);
        },
        error: (error: unknown) => {
          this.saving.set(false);
          const failure = toAppError(error);
          this.problem.set(
            failure.kind === 'validation'
              ? 'Some lines need fixing before this can be saved.'
              : failure.message,
          );
          this.problemDetails.set(detailsOf(failure));
          resolve(false);
        },
      });
    });
  }

  /** Called by the leave guard: true when it is fine to leave. */
  confirmLeave(): Promise<boolean> {
    if (!this.dirty()) return Promise.resolve(true);
    return new Promise((resolve) => this.leaving.set(resolve));
  }

  async leaveSave(): Promise<void> {
    const ok = await this.save();
    this.leaveWith(ok);
  }

  leaveWith(ok: boolean): void {
    const resolve = this.leaving();
    this.leaving.set(null);
    resolve?.(ok);
  }

  @HostListener('window:beforeunload', ['$event'])
  warnBeforeClosing(event: BeforeUnloadEvent): void {
    if (this.dirty()) event.preventDefault();
  }
}

function detailsOf(error: AppError): string[] {
  return (error.details.fieldErrors ?? []).map((f) => f.message);
}
