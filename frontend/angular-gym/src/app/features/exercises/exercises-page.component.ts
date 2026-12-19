import { Component, OnInit, inject, signal } from '@angular/core';
import { createListLoader } from '../../core/state/load-state';
import { toAppError } from '../../core/error/error.interceptor';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../shared/ui/view-state.component';
import { Exercise, ExerciseService } from '../programs/exercise-picker/exercise.service';
import { ExerciseFormComponent } from './exercise-form.component';

/** Exercise library page (board: web-exercises). Platform exercises are read-only: clone one to change it. */
@Component({
  selector: 'app-exercises-page',
  standalone: true,
  imports: [ExerciseFormComponent, StatusChipComponent, ViewStateComponent],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / Exercise library</nav>
    <div class="head">
      <h1>Exercise library</h1>
      <button type="button" class="primary" data-testid="new" (click)="startNew()">
        New exercise
      </button>
    </div>
    <input
      type="search"
      aria-label="Search exercises"
      placeholder="Search exercises"
      class="search"
      data-testid="search"
      (input)="search($any($event.target).value)"
    />

    <app-view-state
      [state]="loader.state()"
      emptyMessage="No exercises match."
      emptyActionLabel="New exercise"
      (emptyAction)="startNew()"
      (retry)="loader.load()"
    >
      <table>
        <thead>
          <tr>
            <th scope="col">Exercise</th>
            <th scope="col">Pattern</th>
            <th scope="col">Source</th>
            <th scope="col"><span class="sr">Actions</span></th>
          </tr>
        </thead>
        <tbody>
          @for (exercise of exercises(); track exercise.id) {
            <tr data-testid="exercise">
              <td>
                <strong>{{ exercise.name }}</strong>
                <div class="hint">{{ exercise.difficulty }}</div>
              </td>
              <td>{{ exercise.movement_pattern }}</td>
              <td>
                @if (exercise.gym_id) {
                  <app-status-chip kind="info" label="Your gym" />
                } @else {
                  <app-status-chip kind="on-track" label="Platform" />
                }
              </td>
              <td class="actions">
                <button type="button" data-testid="clone" (click)="clone(exercise)">
                  Clone<span class="sr"> {{ exercise.name }}</span>
                </button>
                @if (exercise.gym_id) {
                  <button type="button" data-testid="edit" (click)="edit(exercise)">
                    Edit<span class="sr"> {{ exercise.name }}</span>
                  </button>
                  <button type="button" data-testid="retire" (click)="retire(exercise)">
                    Retire<span class="sr"> {{ exercise.name }}</span>
                  </button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </app-view-state>

    @if (notice()) {
      <p role="status" class="ok" data-testid="notice">{{ notice() }}</p>
    }
    @if (problem()) {
      <p role="alert" class="error" data-testid="problem">{{ problem() }}</p>
    }

    @if (editing() !== undefined) {
      <app-exercise-form
        [exercise]="editing() ?? null"
        (saved)="saved($event)"
        (cancelled)="editing.set(undefined)"
      />
    }
  `,
  styles: `
    .crumb {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .head {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;
    }
    h1 {
      font: var(--text-large-title);
      color: var(--color-label);
      margin: 4px 0 8px;
    }
    .search {
      min-height: 44px;
      width: 100%;
      max-width: 480px;
      padding: 0 12px;
      margin-bottom: 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
    }
    table {
      width: 100%;
      border-collapse: collapse;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    th {
      text-align: left;
      padding: 8px;
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    td {
      padding: 12px 8px;
      border-top: 1px solid var(--color-separator);
      font: var(--text-subhead);
    }
    .actions {
      display: flex;
      gap: 8px;
      flex-wrap: wrap;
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
    .ok {
      font: var(--text-footnote);
      color: #17692f;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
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
      font: var(--text-headline);
    }
    button:focus-visible,
    input:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ExercisesPageComponent implements OnInit {
  private readonly service = inject(ExerciseService);
  private query = '';

  readonly loader = createListLoader(() => this.service.search({ q: this.query }));
  /** undefined: no form; null: a new exercise; an exercise: editing it. */
  readonly editing = signal<Exercise | null | undefined>(undefined);
  readonly notice = signal('');
  readonly problem = signal('');

  ngOnInit(): void {
    this.loader.load();
  }

  exercises(): Exercise[] {
    const state = this.loader.state();
    return state.status === 'success' ? state.data : [];
  }

  search(value: string): void {
    this.query = value;
    this.loader.load();
  }

  startNew(): void {
    this.editing.set(null);
  }

  edit(exercise: Exercise): void {
    this.editing.set(exercise);
  }

  saved(exercise: Exercise): void {
    this.editing.set(undefined);
    this.notice.set(`${exercise.name} was saved.`);
    this.loader.load();
  }

  clone(exercise: Exercise): void {
    this.problem.set('');
    this.service.clone(exercise.id).subscribe({
      next: (copy) => {
        this.notice.set(`Cloned as ${copy.name}. Edit it to make it yours.`);
        this.loader.load();
        this.editing.set(copy);
      },
      error: (error: unknown) => this.problem.set(toAppError(error).message),
    });
  }

  retire(exercise: Exercise): void {
    this.problem.set('');
    this.service.retire(exercise.id).subscribe({
      next: () => {
        this.notice.set(`${exercise.name} was retired. Past logs keep it.`);
        this.loader.load();
      },
      error: (error: unknown) => this.problem.set(toAppError(error).message),
    });
  }
}
