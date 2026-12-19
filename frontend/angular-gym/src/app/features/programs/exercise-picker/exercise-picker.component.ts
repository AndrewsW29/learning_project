import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { toAppError } from '../../../core/error/error.interceptor';
import { LoadState } from '../../../core/state/load-state';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { Equipment, Exercise, ExerciseService } from './exercise.service';

/** What the coach picked, and whether they chose an exercise that loads an injured area anyway. */
export interface ExerciseChoice {
  exercise: Exercise;
  addedAnyway: boolean;
  /** The injured areas the exercise loads, kept so the program can show why it was flagged. */
  flaggedRegions: string[];
}

/** Add-exercise panel (board: web-program). Searches the library and keeps injured areas in mind. */
@Component({
  selector: 'app-exercise-picker',
  standalone: true,
  imports: [FormsModule, StatusChipComponent, ViewStateComponent],
  template: `
    <section class="panel" aria-labelledby="picker-title">
      <h2 id="picker-title">Add exercise</h2>
      <input
        type="search"
        aria-label="Search exercises"
        placeholder="Search exercises"
        data-testid="search"
        [ngModel]="text()"
        (ngModelChange)="onText($event)"
      />
      <label class="select">
        Equipment
        <select
          [ngModel]="equipment()"
          (ngModelChange)="onEquipment($event)"
          data-testid="equipment"
        >
          <option value="">Any</option>
          @for (item of equipmentList(); track item.id) {
            <option [value]="item.code">{{ item.name }}</option>
          }
        </select>
      </label>
      @if (clientId()) {
        <label class="toggle">
          <input
            type="checkbox"
            data-testid="hide"
            [ngModel]="hide()"
            (ngModelChange)="onHide($event)"
          />
          Hide exercises {{ clientName() }} should avoid
        </label>
      }

      <app-view-state [state]="state()" emptyMessage="No exercises match." (retry)="load()">
        <ul>
          @for (exercise of exercises(); track exercise.id) {
            <li data-testid="exercise">
              <span class="name">
                <strong>{{ exercise.name }}</strong>
                <span class="hint"
                  >{{ exercise.movement_pattern }} · {{ exercise.difficulty }}</span
                >
                @if (flagged(exercise).length) {
                  <app-status-chip kind="safety" [label]="'Avoid for ' + clientName()" />
                  <span class="hint" data-testid="reason">{{ reason(exercise) }}</span>
                } @else if (clientId() && regions().length) {
                  <app-status-chip kind="on-track" [label]="'Safe for ' + clientName()" />
                }
              </span>
              <button type="button" data-testid="add" (click)="add(exercise)">
                Add<span class="sr"> {{ exercise.name }}</span>
              </button>
            </li>
          }
        </ul>
      </app-view-state>

      @if (confirming(); as pending) {
        <div
          class="confirm"
          role="alertdialog"
          aria-labelledby="confirm-title"
          data-testid="confirm"
        >
          <p id="confirm-title">
            {{ pending.name }} loads an area {{ clientName() }} has injured ({{
              flagged(pending).join(', ')
            }}). Add it anyway?
          </p>
          <div class="actions">
            <button
              type="button"
              class="primary"
              data-testid="add-anyway"
              (click)="addAnyway(pending)"
            >
              Add anyway
            </button>
            <button type="button" data-testid="keep-out" (click)="confirming.set(null)">
              Keep it out
            </button>
          </div>
        </div>
      }
    </section>
  `,
  styles: `
    .panel {
      display: flex;
      flex-direction: column;
      gap: 12px;
      max-width: 520px;
      padding: 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    h2 {
      font: var(--text-headline);
      margin: 0;
    }
    input[type='search'],
    select {
      min-height: 44px;
      padding: 0 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    .select {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
    }
    .toggle {
      display: flex;
      align-items: center;
      gap: 8px;
      min-height: 44px;
      font: var(--text-subhead);
    }
    ul {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    li {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
    }
    .name {
      display: flex;
      flex-direction: column;
      gap: 2px;
      font: var(--text-subhead);
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .sr {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
    .confirm {
      border: 1px solid #b3261e;
      border-radius: var(--radius-row);
      padding: 12px;
      background: #fde4e2;
    }
    .confirm p {
      margin: 0 0 8px;
      font: var(--text-subhead);
      color: #111114;
    }
    .actions {
      display: flex;
      gap: 12px;
    }
    button {
      min-height: 44px;
      min-width: 44px;
      padding: 0 16px;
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
    }
    button:focus-visible,
    input:focus-visible,
    select:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ExercisePickerComponent implements OnInit {
  private readonly service = inject(ExerciseService);

  /** The client the program is for; leave empty for a template. */
  readonly clientId = input<string | null>(null);
  readonly clientName = input('the client');
  readonly chosen = output<ExerciseChoice>();

  readonly state = signal<LoadState<Exercise[]>>({ status: 'loading' });
  readonly equipmentList = signal<Equipment[]>([]);
  readonly regions = signal<string[]>([]);
  readonly text = signal('');
  readonly equipment = signal('');
  readonly hide = signal(true);
  readonly confirming = signal<Exercise | null>(null);

  ngOnInit(): void {
    this.service
      .equipment()
      .subscribe({ next: (list) => this.equipmentList.set(list), error: () => undefined });
    const client = this.clientId();
    if (client) {
      this.service
        .activeInjuryRegions(client)
        .subscribe({ next: (r) => this.regions.set(r), error: () => undefined });
    }
    this.load();
  }

  exercises(): Exercise[] {
    const state = this.state();
    return state.status === 'success' ? state.data : [];
  }

  /** The injured areas this exercise loads. */
  flagged(exercise: Exercise): string[] {
    const injured = this.regions();
    return (exercise.contraindications ?? [])
      .map((c) => c.body_region)
      .filter((region) => injured.includes(region));
  }

  reason(exercise: Exercise): string {
    const flagged = this.flagged(exercise);
    const notes = (exercise.contraindications ?? [])
      .filter((c) => flagged.includes(c.body_region) && c.note)
      .map((c) => c.note);
    return [flagged.join(', '), ...notes].join(' · ');
  }

  load(): void {
    this.state.set({ status: 'loading' });
    const client = this.clientId();
    this.service
      .search({
        q: this.text(),
        equipment: this.equipment(),
        safeForClientId: client && this.hide() ? client : undefined,
      })
      .subscribe({
        next: (rows) =>
          this.state.set(
            rows.length === 0 ? { status: 'empty' } : { status: 'success', data: rows },
          ),
        error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
      });
  }

  onText(value: string): void {
    this.text.set(value);
    this.load();
  }

  onEquipment(value: string): void {
    this.equipment.set(value);
    this.load();
  }

  onHide(value: boolean): void {
    this.hide.set(value);
    this.load();
  }

  add(exercise: Exercise): void {
    if (this.flagged(exercise).length) {
      this.confirming.set(exercise);
      return;
    }
    this.chosen.emit({ exercise, addedAnyway: false, flaggedRegions: [] });
  }

  addAnyway(exercise: Exercise): void {
    this.confirming.set(null);
    this.chosen.emit({ exercise, addedAnyway: true, flaggedRegions: this.flagged(exercise) });
  }
}
