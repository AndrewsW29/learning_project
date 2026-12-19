import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toAppError } from '../../core/error/error.interceptor';
import { Client, ClientService } from './client.service';

const MIN_HEIGHT = 100;
const MAX_HEIGHT = 250;

/** Create or edit a client (board: web-clients). The sex field is "Sex used for calculations", apart from gender. */
@Component({
  selector: 'app-client-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  template: `
    <form
      [formGroup]="form"
      (ngSubmit)="submit()"
      class="card"
      [attr.aria-label]="client() ? 'Edit client' : 'New client'"
    >
      <h2>{{ client() ? 'Edit client' : 'New client' }}</h2>
      @if (!client()) {
        <label>Full name <input formControlName="full_name" autocomplete="off" /></label>
        @if (invalid('full_name')) {
          <span class="error" role="alert">Enter their name.</span>
        }
        <label>Email <input formControlName="email" type="email" autocomplete="off" /></label>
        @if (invalid('email')) {
          <span class="error" role="alert">Enter a valid email.</span>
        }
        <label>Phone <input formControlName="phone" type="tel" /></label>
      }
      <label>Date of birth <input formControlName="date_of_birth" type="date" /></label>
      @if (invalid('date_of_birth')) {
        <span class="error" role="alert">Enter their date of birth.</span>
      }
      <label>
        Sex used for calculations
        <select formControlName="sex_for_formulas">
          <option value="male">Male</option>
          <option value="female">Female</option>
        </select>
      </label>
      <span class="hint">Used in body-fat and calorie equations. It is not their gender.</span>
      <label>Gender identity (optional) <input formControlName="gender_identity" /></label>
      <label
        >Height (cm)
        <input formControlName="height_cm" type="number" step="0.1" inputmode="decimal"
      /></label>
      @if (invalid('height_cm')) {
        <span class="error" role="alert">Height is between 100 and 250 cm.</span>
      }
      <label>
        Training experience
        <select formControlName="training_experience">
          <option value="beginner">Beginner</option>
          <option value="intermediate">Intermediate</option>
          <option value="advanced">Advanced</option>
        </select>
      </label>
      <label>
        Equipment
        <select formControlName="equipment_access">
          <option value="full_gym">Full gym</option>
          <option value="home_basic">Home, basic</option>
          <option value="bodyweight">Bodyweight</option>
        </select>
      </label>
      <label>
        Activity level
        <select formControlName="activity_level">
          <option value="sedentary">Sedentary</option>
          <option value="light">Light</option>
          <option value="moderate">Moderate</option>
          <option value="very_active">Very active</option>
          <option value="extra_active">Extra active</option>
        </select>
      </label>
      <label>Notes <textarea formControlName="notes" rows="3"></textarea></label>
      @if (problem()) {
        <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
      }
      <div class="actions">
        <button type="submit" class="primary" [disabled]="saving()">
          {{ client() ? 'Save changes' : 'Create client' }}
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
      max-width: 520px;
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
    input,
    select,
    textarea {
      min-height: 44px;
      padding: 8px 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
      margin-top: -8px;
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
export class ClientFormComponent implements OnInit {
  private readonly service = inject(ClientService);
  private readonly fb = inject(FormBuilder).nonNullable;

  /** Set to edit an existing client; leave empty to create one. */
  readonly client = input<Client | null>(null);
  readonly saved = output<Client>();
  readonly cancelled = output<void>();

  readonly saving = signal(false);
  readonly problem = signal('');

  readonly form = this.fb.group({
    full_name: ['', [Validators.required, Validators.pattern(/\S/)]],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    date_of_birth: ['', Validators.required],
    sex_for_formulas: ['male', Validators.required],
    gender_identity: [''],
    height_cm: [
      null as number | null,
      [Validators.required, Validators.min(MIN_HEIGHT), Validators.max(MAX_HEIGHT)],
    ],
    training_experience: ['beginner'],
    equipment_access: ['full_gym'],
    activity_level: ['light'],
    notes: [''],
  });

  ngOnInit(): void {
    const existing = this.client();
    if (!existing) return;
    this.form.controls.full_name.disable();
    this.form.controls.email.disable();
    this.form.controls.phone.disable();
    this.form.patchValue({
      date_of_birth: existing.date_of_birth,
      sex_for_formulas: existing.sex_for_formulas,
      gender_identity: existing.gender_identity ?? '',
      height_cm: existing.height_cm,
      training_experience: existing.training_experience,
      equipment_access: existing.equipment_access,
      activity_level: existing.activity_level,
      notes: existing.notes ?? '',
    });
  }

  invalid(name: keyof ClientFormComponent['form']['controls']): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.problem.set('');
    const v = this.form.getRawValue();
    const shared = {
      date_of_birth: v.date_of_birth,
      sex_for_formulas: v.sex_for_formulas as 'male' | 'female',
      gender_identity: v.gender_identity.trim() || null,
      height_cm: v.height_cm as number,
      training_experience: v.training_experience as 'beginner',
      equipment_access: v.equipment_access as 'full_gym',
      activity_level: v.activity_level as 'light',
      notes: v.notes.trim() || null,
    };
    const existing = this.client();
    const request = existing
      ? this.service.update(existing.id, shared)
      : this.service.create({
          ...shared,
          full_name: v.full_name.trim(),
          email: v.email.trim(),
          phone: v.phone.trim() || null,
        });
    request.subscribe({
      next: (client) => {
        this.saving.set(false);
        this.saved.emit(client);
      },
      error: (error: unknown) => {
        this.saving.set(false);
        const failure = toAppError(error);
        this.problem.set(
          failure.kind === 'conflict'
            ? 'This person is already a client of this gym.'
            : failure.message,
        );
      },
    });
  }
}
