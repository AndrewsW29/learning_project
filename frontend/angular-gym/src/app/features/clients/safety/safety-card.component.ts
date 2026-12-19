import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../../core/auth/auth.service';
import { Roles } from '../../../core/auth/roles';
import { toAppError } from '../../../core/error/error.interceptor';
import { LoadState } from '../../../core/state/load-state';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { HealthScreening, ScreeningService } from '../screening/screening.service';

/**
 * Safety card on the client page. A flagged, uncleared client shows "Clearance needed" with no way to dismiss it;
 * only recording clearance (who cleared them, and when) removes it. Board: web-client.
 */
@Component({
  selector: 'app-safety-card',
  standalone: true,
  imports: [FormsModule, StatusChipComponent, ViewStateComponent],
  template: `
    <section class="card" aria-labelledby="safety-title" data-testid="safety">
      <h2 id="safety-title">Safety</h2>
      <app-view-state [state]="state()" emptyMessage="No health screening yet." (retry)="load()">
        @if (blocked()) {
          <div class="flag" role="alert">
            <app-status-chip kind="safety" label="Clearance needed" />
            <p>
              This client answered yes on the PAR-Q+. Programs and sessions stay blocked until a
              doctor's clearance is recorded.
            </p>
          </div>
          @if (canRecord) {
            @if (!recording()) {
              <button
                type="button"
                class="primary"
                data-testid="request"
                (click)="recording.set(true)"
              >
                Record clearance
              </button>
            } @else {
              <form (ngSubmit)="record()" aria-label="Record clearance">
                <label
                  >Who cleared them
                  <input
                    name="note"
                    [ngModel]="note()"
                    (ngModelChange)="note.set($event)"
                    autocomplete="off"
                /></label>
                <label
                  >Date
                  <input name="on" type="date" [ngModel]="on()" (ngModelChange)="on.set($event)"
                /></label>
                @if (problem()) {
                  <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
                }
                <div class="actions">
                  <button type="submit" class="primary" [disabled]="saving()">
                    Save clearance
                  </button>
                  <button type="button" (click)="recording.set(false)">Cancel</button>
                </div>
              </form>
            }
          } @else {
            <p class="hint">Ask a trainer or gym admin to record the clearance.</p>
          }
        } @else {
          <app-status-chip kind="on-track" label="No safety flags" />
        }
      </app-view-state>
    </section>
  `,
  styles: `
    .card {
      display: flex;
      flex-direction: column;
      gap: 12px;
      max-width: 640px;
      margin-top: 16px;
      padding: 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    h2 {
      font: var(--text-headline);
      margin: 0;
    }
    .flag {
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .flag p,
    .hint {
      margin: 0;
      font: var(--text-subhead);
      color: var(--color-secondary);
    }
    form {
      display: flex;
      flex-direction: column;
      gap: 12px;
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
      padding: 0 16px;
      border-radius: var(--radius-row);
      border: 1px solid var(--color-separator);
      background: #fff;
      font: var(--text-subhead);
      cursor: pointer;
      align-self: flex-start;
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
export class SafetyCardComponent {
  private readonly service = inject(ScreeningService);
  private readonly auth = inject(AuthService);

  readonly clientId = input.required<string>();

  readonly canRecord = this.auth.hasAnyRole([Roles.GymAdmin, Roles.Trainer]);
  readonly state = signal<LoadState<HealthScreening | null>>({ status: 'loading' });
  readonly recording = signal(false);
  readonly note = signal('');
  readonly on = signal(new Date().toISOString().slice(0, 10));
  readonly saving = signal(false);
  readonly problem = signal('');

  constructor() {
    effect(() => {
      this.service.revision();
      untracked(() => this.load());
    });
  }

  /** The newest screening decides, like the backend's clearance gate. */
  private latest(): HealthScreening | null {
    const state = this.state();
    return state.status === 'success' ? state.data : null;
  }

  blocked(): boolean {
    const latest = this.latest();
    return !!latest && latest.clearance_required && !latest.clearance_recorded_at;
  }

  load(): void {
    this.state.set({ status: 'loading' });
    this.service.list(this.clientId()).subscribe({
      next: (rows) =>
        this.state.set(
          rows.length === 0 ? { status: 'empty' } : { status: 'success', data: rows[0] },
        ),
      error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
    });
  }

  record(): void {
    const latest = this.latest();
    if (!latest) return;
    if (!this.note().trim()) {
      this.problem.set('Enter who cleared them.');
      return;
    }
    this.saving.set(true);
    this.problem.set('');
    const day = this.on();
    const moment = new Date(`${day}T12:00:00Z`);
    this.service
      .recordClearance(this.clientId(), latest.id, {
        clearance_note: this.note().trim(),
        clearance_recorded_at: (moment.getTime() > Date.now() ? new Date() : moment).toISOString(),
      })
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.recording.set(false);
          this.note.set('');
        },
        error: (error: unknown) => {
          this.saving.set(false);
          const failure = toAppError(error);
          this.problem.set(
            failure.kind === 'conflict'
              ? 'Clearance was already recorded. Refresh to see it.'
              : failure.message,
          );
        },
      });
  }
}
