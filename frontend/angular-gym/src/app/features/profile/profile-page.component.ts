import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toAppError } from '../../core/error/error.interceptor';
import { LoadState } from '../../core/state/load-state';
import { ViewStateComponent } from '../../shared/ui/view-state.component';
import { CurrentUser, ProfileService } from './profile.service';
import { UnitSystem } from './units';

/** Profile and units (board: web-profile). Stored values stay metric; units only change the display. */
@Component({
  selector: 'app-profile-page',
  standalone: true,
  imports: [ReactiveFormsModule, ViewStateComponent],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / Profile</nav>
    <h1>Profile</h1>
    <app-view-state [state]="state()" emptyMessage="No profile found." (retry)="load()">
      <div class="grid">
        <form [formGroup]="form" (ngSubmit)="save()" class="card" aria-label="Profile">
          <label>Full name <input formControlName="full_name" autocomplete="name" /></label>
          @if (form.controls.full_name.invalid && form.controls.full_name.touched) {
            <span class="error" role="alert">Enter your name.</span>
          }
          <label>Preferred name <input formControlName="preferred_name" /></label>
          <label>Phone <input formControlName="phone" type="tel" autocomplete="tel" /></label>
          @if (roleSummary()) {
            <span class="chip" data-testid="roles">{{ roleSummary() }}</span>
          }

          <h2>Units</h2>
          <p class="hint">Stored values stay metric; this only changes what you see.</p>
          <div role="group" aria-label="Units" class="tabs">
            <button
              type="button"
              [attr.aria-pressed]="units() === 'metric'"
              (click)="pick('metric')"
            >
              Metric (kg, cm)
            </button>
            <button
              type="button"
              [attr.aria-pressed]="units() === 'imperial'"
              (click)="pick('imperial')"
            >
              Imperial (lb, in)
            </button>
          </div>

          @if (problem()) {
            <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
          }
          @if (saved()) {
            <p class="ok" role="status" data-testid="saved">Saved.</p>
          }
          <button type="submit" class="primary" [disabled]="saving()">Save changes</button>
        </form>
      </div>
    </app-view-state>
  `,
  styles: `
    .crumb {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    h1 {
      font: var(--text-large-title);
      color: var(--color-label);
      margin: 4px 0 16px;
    }
    h2 {
      font: var(--text-headline);
      margin: 8px 0 0;
    }
    .card {
      display: flex;
      flex-direction: column;
      gap: 12px;
      max-width: 520px;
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
    .chip {
      align-self: flex-start;
      padding: 3px 10px;
      border-radius: 999px;
      background: #e6f0fc;
      color: #0859bb;
      font: var(--text-footnote);
      font-weight: 600;
    }
    .tabs {
      display: flex;
      background: #e5e5ea;
      border-radius: var(--radius-row);
      padding: 2px;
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
    .error {
      font: var(--text-footnote);
      color: #b3261e;
      margin: 0;
    }
    .ok {
      font: var(--text-footnote);
      color: #17692f;
      margin: 0;
    }
    button.primary {
      min-height: 44px;
      padding: 0 18px;
      border: 0;
      border-radius: var(--radius-row);
      background: var(--color-accent);
      color: #fff;
      font: var(--text-headline);
      cursor: pointer;
    }
    button:focus-visible,
    input:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ProfilePageComponent implements OnInit {
  private readonly service = inject(ProfileService);
  private readonly fb = inject(FormBuilder).nonNullable;

  readonly state = signal<LoadState<CurrentUser>>({ status: 'loading' });
  readonly units = signal<UnitSystem>('metric');
  readonly saving = signal(false);
  readonly saved = signal(false);
  readonly problem = signal('');
  readonly roleSummary = signal('');

  readonly form = this.fb.group({
    full_name: ['', [Validators.required, Validators.pattern(/\S/)]],
    preferred_name: [''],
    phone: [''],
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.state.set({ status: 'loading' });
    this.service.me().subscribe({
      next: (me) => {
        this.form.reset({
          full_name: me.user.full_name,
          preferred_name: me.user.preferred_name ?? '',
          phone: me.user.phone ?? '',
        });
        this.units.set(me.user.display_units ?? 'metric');
        this.roleSummary.set(me.memberships.map((m) => m.role.replace('_', ' ')).join(' · '));
        this.state.set({ status: 'success', data: me });
      },
      error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
    });
  }

  pick(units: UnitSystem): void {
    this.units.set(units);
    this.saved.set(false);
  }

  save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.saved.set(false);
    this.problem.set('');
    this.service
      .update({
        full_name: value.full_name.trim(),
        preferred_name: value.preferred_name.trim() || null,
        phone: value.phone.trim() || null,
        display_units: this.units(),
      })
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.saved.set(true);
        },
        error: (error: unknown) => {
          this.saving.set(false);
          this.problem.set(toAppError(error).message);
        },
      });
  }
}
