import { SlicePipe } from '@angular/common';
import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { toAppError } from '../../../core/error/error.interceptor';
import { LoadState } from '../../../core/state/load-state';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { PAR_Q_QUESTIONS, signatureInstant } from './par-q-questions';
import { HealthScreening, ScreeningService } from './screening.service';

/** PAR-Q+ on a client's page: past screenings, and a form a coach fills in on the client's behalf. */
@Component({
  selector: 'app-screening-form',
  standalone: true,
  imports: [SlicePipe, FormsModule, StatusChipComponent, ViewStateComponent],
  template: `
    <section class="card" aria-labelledby="screening-title">
      <h2 id="screening-title">Health screening (PAR-Q+)</h2>
      <app-view-state [state]="state()" emptyMessage="No screening yet." (retry)="load()">
        <ul>
          @for (s of screenings(); track s.id) {
            <li data-testid="screening">
              <span>{{ s.signed_at | slice: 0 : 10 }} · signed by {{ s.signed_name }}</span>
              @if (s.clearance_required && !s.clearance_recorded_at) {
                <app-status-chip kind="safety" label="Clearance needed" />
              } @else if (s.clearance_required) {
                <app-status-chip kind="on-track" label="Cleared" />
              } @else {
                <app-status-chip kind="on-track" label="No clearance needed" />
              }
            </li>
          }
        </ul>
      </app-view-state>

      @if (!open()) {
        <button type="button" data-testid="start" (click)="open.set(true)">New screening</button>
      } @else {
        <form (ngSubmit)="submit()" aria-label="PAR-Q+ questionnaire">
          @for (q of questions; track q.id) {
            <fieldset>
              <legend>{{ q.text }}</legend>
              <label
                ><input
                  type="radio"
                  [name]="q.id"
                  [value]="false"
                  [ngModel]="answers()[q.id]"
                  (ngModelChange)="answer(q.id, $event)"
                />
                No</label
              >
              <label
                ><input
                  type="radio"
                  [name]="q.id"
                  [value]="true"
                  [ngModel]="answers()[q.id]"
                  (ngModelChange)="answer(q.id, $event)"
                />
                Yes</label
              >
            </fieldset>
          }
          <label
            >Signed name
            <input
              name="signedName"
              [ngModel]="signedName()"
              (ngModelChange)="signedName.set($event)"
              autocomplete="off"
          /></label>
          <label
            >Signature date
            <input
              name="signedOn"
              type="date"
              [ngModel]="signedOn()"
              (ngModelChange)="signedOn.set($event)"
          /></label>
          @if (problem()) {
            <p class="error" role="alert" data-testid="problem">{{ problem() }}</p>
          }
          <div class="actions">
            <button type="submit" class="primary" [disabled]="saving()">Save screening</button>
            <button type="button" (click)="cancel()">Cancel</button>
          </div>
        </form>
      }
      @if (notice()) {
        <p role="status" class="ok" data-testid="notice">{{ notice() }}</p>
      }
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
      font: var(--text-subhead);
    }
    form {
      display: flex;
      flex-direction: column;
      gap: 12px;
    }
    fieldset {
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      padding: 8px 12px;
    }
    legend {
      font: var(--text-subhead);
      font-weight: 600;
      padding: 0 4px;
    }
    fieldset label {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      min-height: 44px;
      margin-right: 16px;
      font: var(--text-body);
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      font: var(--text-subhead);
      font-weight: 600;
    }
    fieldset label {
      flex-direction: row;
      font-weight: 400;
    }
    input[type='text'],
    input:not([type]),
    input[type='date'] {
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
    .ok {
      font: var(--text-footnote);
      color: #17692f;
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
export class ScreeningFormComponent {
  private readonly service = inject(ScreeningService);

  readonly clientId = input.required<string>();
  readonly questions = PAR_Q_QUESTIONS;

  readonly state = signal<LoadState<HealthScreening[]>>({ status: 'loading' });
  readonly open = signal(false);
  readonly answers = signal<Record<string, boolean | undefined>>({});
  readonly signedName = signal('');
  readonly signedOn = signal(new Date().toISOString().slice(0, 10));
  readonly saving = signal(false);
  readonly problem = signal('');
  readonly notice = signal('');

  constructor() {
    // loads once the client id is known, and again whenever a screening or clearance is saved
    effect(() => {
      this.service.revision();
      untracked(() => this.load());
    });
  }

  screenings(): HealthScreening[] {
    const state = this.state();
    return state.status === 'success' ? state.data : [];
  }

  load(): void {
    this.state.set({ status: 'loading' });
    this.service.list(this.clientId()).subscribe({
      next: (rows) =>
        this.state.set(rows.length === 0 ? { status: 'empty' } : { status: 'success', data: rows }),
      error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
    });
  }

  answer(id: string, value: boolean): void {
    this.answers.update((current) => ({ ...current, [id]: value }));
  }

  cancel(): void {
    this.open.set(false);
    this.problem.set('');
  }

  submit(): void {
    const answers = this.answers();
    if (this.questions.some((q) => answers[q.id] === undefined)) {
      this.problem.set('Answer every question with yes or no.');
      return;
    }
    if (!this.signedName().trim() || !this.signedOn()) {
      this.problem.set('Enter the signed name and the signature date.');
      return;
    }
    this.saving.set(true);
    this.problem.set('');
    this.service
      .submit(this.clientId(), {
        screening_type: 'par_q_plus',
        answers: answers as Record<string, boolean>,
        signed_at: signatureInstant(this.signedOn()),
        signed_name: this.signedName().trim(),
      })
      .subscribe({
        next: (screening) => {
          this.saving.set(false);
          this.notice.set(
            screening.clearance_required
              ? 'Saved. This client needs a doctor’s clearance before training.'
              : 'Saved. No clearance needed.',
          );
          this.open.set(false);
          this.answers.set({});
        },
        error: (error: unknown) => {
          this.saving.set(false);
          this.problem.set(toAppError(error).message);
        },
      });
  }
}
