import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toAppError } from '../../core/error/error.interceptor';
import { createListLoader } from '../../core/state/load-state';
import { ViewStateComponent } from '../../shared/ui/view-state.component';
import { GymService } from './gym.service';

const SLUG_PATTERN = /^[a-z0-9]+(-[a-z0-9]+)*$/;

/** Platform admin only: every gym, and a form to open a new one (board: web-gym-settings). */
@Component({
  selector: 'app-gyms-page',
  standalone: true,
  imports: [DatePipe, ReactiveFormsModule, ViewStateComponent],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / Gyms</nav>
    <div class="head">
      <h1>Gyms</h1>
      <button type="button" class="primary" data-testid="new-gym" (click)="showForm.set(true)">
        New gym
      </button>
    </div>

    <app-view-state
      [state]="loader.state()"
      emptyMessage="No gyms yet."
      emptyActionLabel="New gym"
      (emptyAction)="showForm.set(true)"
      (retry)="loader.load()"
    >
      @if (loader.state().status === 'success') {
        <table>
          <thead>
            <tr>
              <th scope="col">Gym</th>
              <th scope="col">Slug</th>
              <th scope="col">Time zone</th>
              <th scope="col">Created</th>
            </tr>
          </thead>
          <tbody>
            @for (gym of gyms(); track gym.id) {
              <tr data-testid="gym-row">
                <td>
                  <strong>{{ gym.name }}</strong>
                </td>
                <td>{{ gym.slug }}</td>
                <td>{{ gym.timezone }}</td>
                <td>{{ gym.created_at | date: 'mediumDate' }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </app-view-state>

    @if (created()) {
      <p role="status" class="ok" data-testid="created">
        Gym "{{ created() }}" created. The first admin has been invited.
      </p>
    }

    @if (showForm()) {
      <form [formGroup]="form" (ngSubmit)="submit()" class="card" aria-labelledby="new-gym-title">
        <h2 id="new-gym-title">New gym</h2>
        <label>Gym name <input formControlName="name" autocomplete="off" /></label>
        @if (invalid('name')) {
          <span class="error" role="alert">Enter a gym name.</span>
        }
        <label>Slug <input formControlName="slug" autocomplete="off" /></label>
        @if (invalid('slug')) {
          <span class="error" role="alert"
            >Use lowercase letters, digits and dashes, like iron-works.</span
          >
        }
        <label
          >First admin email
          <input formControlName="first_admin_email" type="email" autocomplete="off"
        /></label>
        @if (invalid('first_admin_email')) {
          <span class="error" role="alert">Enter a valid email.</span>
        }
        <p class="hint">They get an invitation and become the first gym admin.</p>
        @if (problem()) {
          <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
        }
        <div class="actions">
          <button type="submit" class="primary" [disabled]="saving()">Create gym</button>
          <button type="button" (click)="cancel()">Cancel</button>
        </div>
      </form>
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
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
    }
    input {
      min-height: 44px;
      padding: 0 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
      margin: 0;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
      margin: 0;
    }
    .ok {
      font: var(--text-footnote);
      color: #17692f;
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
      font: var(--text-headline);
      cursor: pointer;
    }
    button.primary {
      background: var(--color-accent);
      color: #fff;
      border: 0;
    }
    button:focus-visible,
    input:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class GymsPageComponent implements OnInit {
  private readonly service = inject(GymService);
  private readonly fb = inject(FormBuilder).nonNullable;

  readonly loader = createListLoader(() => this.service.list());
  readonly showForm = signal(false);
  readonly saving = signal(false);
  readonly problem = signal('');
  readonly created = signal('');

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.pattern(/\S/)]],
    slug: ['', [Validators.required, Validators.pattern(SLUG_PATTERN)]],
    first_admin_email: ['', [Validators.required, Validators.email]],
  });

  ngOnInit(): void {
    this.loader.load();
  }

  gyms() {
    const state = this.loader.state();
    return state.status === 'success' ? state.data : [];
  }

  invalid(name: 'name' | 'slug' | 'first_admin_email'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  cancel(): void {
    this.showForm.set(false);
    this.problem.set('');
    this.form.reset();
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.problem.set('');
    const value = this.form.getRawValue();
    this.service.create({ ...value, name: value.name.trim() }).subscribe({
      next: (gym) => {
        this.saving.set(false);
        this.created.set(gym.name);
        this.cancel();
        this.loader.load();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        const failure = toAppError(error);
        this.problem.set(
          failure.kind === 'conflict'
            ? 'That slug is already taken. Choose another.'
            : failure.message,
        );
      },
    });
  }
}
