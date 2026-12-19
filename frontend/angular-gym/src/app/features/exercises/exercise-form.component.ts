import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toAppError } from '../../core/error/error.interceptor';
import {
  Equipment,
  Exercise,
  ExerciseService,
  Muscle,
} from '../programs/exercise-picker/exercise.service';

const REGIONS = [
  'neck',
  'shoulder',
  'elbow',
  'wrist',
  'chest',
  'upper_back',
  'lower_back',
  'core',
  'hip',
  'knee',
  'ankle',
];

/** Create or edit a gym exercise (board: web-exercises). Platform exercises are cloned first, never edited. */
@Component({
  selector: 'app-exercise-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <form
      [formGroup]="form"
      (ngSubmit)="submit()"
      class="card"
      [attr.aria-label]="exercise() ? 'Edit exercise' : 'New exercise'"
    >
      <h2>{{ exercise() ? 'Edit exercise' : 'New exercise' }}</h2>
      <label>Name <input formControlName="name" autocomplete="off" /></label>
      @if (invalid('name')) {
        <span class="error" role="alert">Enter a name.</span>
      }
      <label>
        Category
        <select formControlName="category">
          <option value="strength">Strength</option>
          <option value="cardio">Cardio</option>
          <option value="mobility">Mobility</option>
          <option value="plyometric">Plyometric</option>
        </select>
      </label>
      <label>
        Movement pattern
        <select formControlName="movement_pattern">
          @for (p of patterns; track p) {
            <option [value]="p">{{ p }}</option>
          }
        </select>
      </label>
      <label>
        Difficulty
        <select formControlName="difficulty">
          <option value="beginner">Beginner</option>
          <option value="intermediate">Intermediate</option>
          <option value="advanced">Advanced</option>
        </select>
      </label>
      <label>
        How it is logged
        <select formControlName="logging_type">
          <option value="weight_reps">Weight and reps</option>
          <option value="reps_only">Reps only</option>
          <option value="time">Time</option>
          <option value="distance_time">Distance and time</option>
        </select>
      </label>
      <label class="check"
        ><input type="checkbox" formControlName="is_unilateral" /> One side at a time</label
      >

      <label>
        Primary muscles
        <select formControlName="primary" multiple size="5" data-testid="primary">
          @for (m of muscles(); track m.id) {
            <option [value]="m.id">{{ m.name }}</option>
          }
        </select>
      </label>
      @if (invalid('primary')) {
        <span class="error" role="alert">Choose at least one primary muscle.</span>
      }
      <label>
        Secondary muscles
        <select formControlName="secondary" multiple size="5" data-testid="secondary">
          @for (m of muscles(); track m.id) {
            <option [value]="m.id">{{ m.name }}</option>
          }
        </select>
      </label>
      <label>
        Equipment
        <select formControlName="equipment" multiple size="4">
          @for (e of equipment(); track e.id) {
            <option [value]="e.id">{{ e.name }}</option>
          }
        </select>
      </label>

      <fieldset>
        <legend>Avoid with an injury to</legend>
        @for (r of regions; track r) {
          <label class="check"
            ><input
              type="checkbox"
              [checked]="avoid().includes(r)"
              (change)="toggleRegion(r, $any($event.target).checked)"
            />
            {{ r }}</label
          >
        }
      </fieldset>

      <label>Instructions <textarea formControlName="instructions" rows="3"></textarea></label>
      <label>Video link <input formControlName="video_url" type="url" /></label>
      @if (problem()) {
        <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
      }
      <div class="actions">
        <button type="submit" class="primary" [disabled]="saving()">
          {{ exercise() ? 'Save changes' : 'Create exercise' }}
        </button>
        <button type="button" (click)="cancelled.emit()">Cancel</button>
      </div>
    </form>
  `,
  styles: `
    .card {
      display: flex;
      flex-direction: column;
      gap: 12px;
      max-width: 560px;
      margin-top: 20px;
      padding: 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    h2 {
      font: var(--text-headline);
      margin: 0;
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
    }
    label.check {
      flex-direction: row;
      align-items: center;
      gap: 8px;
      min-height: 44px;
      font-weight: 400;
    }
    input:not([type='checkbox']),
    select,
    textarea {
      min-height: 44px;
      padding: 8px 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    fieldset {
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      padding: 8px 12px;
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
    }
    legend {
      font: var(--text-subhead);
      font-weight: 600;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
      margin: 0;
    }
    .actions {
      display: flex;
      gap: 12px;
    }
    button {
      min-height: 44px;
      min-width: 44px;
      padding: 0 18px;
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
    input:focus-visible,
    select:focus-visible,
    textarea:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ExerciseFormComponent implements OnInit {
  private readonly service = inject(ExerciseService);
  private readonly fb = inject(FormBuilder).nonNullable;

  /** Set to edit a gym exercise; leave empty to create one. */
  readonly exercise = input<Exercise | null>(null);
  readonly saved = output<Exercise>();
  readonly cancelled = output<void>();

  readonly patterns = ['squat', 'hinge', 'push', 'pull', 'carry', 'lunge', 'core', 'other'];
  readonly regions = REGIONS;
  readonly muscles = signal<Muscle[]>([]);
  readonly equipment = signal<Equipment[]>([]);
  readonly avoid = signal<string[]>([]);
  readonly saving = signal(false);
  readonly problem = signal('');

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.pattern(/\S/)]],
    category: ['strength'],
    movement_pattern: ['other'],
    difficulty: ['beginner'],
    logging_type: ['weight_reps'],
    is_unilateral: [false],
    primary: [[] as string[], Validators.required],
    secondary: [[] as string[]],
    equipment: [[] as string[]],
    instructions: [''],
    video_url: [''],
  });

  ngOnInit(): void {
    this.service
      .muscles()
      .subscribe({ next: (rows) => this.muscles.set(rows), error: () => undefined });
    this.service
      .equipment()
      .subscribe({ next: (rows) => this.equipment.set(rows), error: () => undefined });
    const existing = this.exercise();
    if (!existing) return;
    this.form.patchValue({
      name: existing.name,
      category: existing.category,
      movement_pattern: existing.movement_pattern,
      difficulty: existing.difficulty,
      logging_type: existing.logging_type,
      is_unilateral: existing.is_unilateral,
      primary: (existing.muscles ?? [])
        .filter((m) => m.role === 'primary')
        .map((m) => String(m.muscle_id)),
      secondary: (existing.muscles ?? [])
        .filter((m) => m.role === 'secondary')
        .map((m) => String(m.muscle_id)),
      equipment: (existing.equipment_ids ?? []).map(String),
      instructions: existing.instructions ?? '',
      video_url: existing.video_url ?? '',
    });
    this.avoid.set((existing.contraindications ?? []).map((c) => c.body_region));
  }

  invalid(name: 'name' | 'primary'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  toggleRegion(region: string, on: boolean): void {
    this.avoid.update((list) => (on ? [...list, region] : list.filter((r) => r !== region)));
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const previous = new Map<string, string | null>(
      (this.exercise()?.contraindications ?? []).map((c) => [
        c.body_region as string,
        c.note ?? null,
      ]),
    );
    const payload = {
      name: v.name.trim(),
      category: v.category as 'strength',
      movement_pattern: v.movement_pattern as 'other',
      difficulty: v.difficulty as 'beginner',
      logging_type: v.logging_type as 'weight_reps',
      is_unilateral: v.is_unilateral,
      instructions: v.instructions.trim() || null,
      video_url: v.video_url.trim() || null,
      muscles: [
        ...v.primary.map((id) => ({ muscle_id: Number(id), role: 'primary' as const })),
        ...v.secondary
          .filter((id) => !v.primary.includes(id))
          .map((id) => ({ muscle_id: Number(id), role: 'secondary' as const })),
      ],
      equipment_ids: v.equipment.map(Number),
      contraindications: this.avoid().map((region) => ({
        body_region: region as 'knee',
        note: previous.get(region) ?? null,
      })),
    };
    this.saving.set(true);
    this.problem.set('');
    const existing = this.exercise();
    const request = existing
      ? this.service.update(existing.id, payload)
      : this.service.create(payload);
    request.subscribe({
      next: (exercise) => {
        this.saving.set(false);
        this.saved.emit(exercise);
      },
      error: (error: unknown) => {
        this.saving.set(false);
        const failure = toAppError(error);
        this.problem.set(
          failure.kind === 'conflict'
            ? 'Your gym already has an exercise with that name.'
            : failure.message,
        );
      },
    });
  }
}
