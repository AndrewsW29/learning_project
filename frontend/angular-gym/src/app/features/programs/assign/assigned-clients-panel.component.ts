import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { toAppError } from '../../../core/error/error.interceptor';
import { LoadState } from '../../../core/state/load-state';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../../shared/ui/view-state.component';
import { Client, ClientService } from '../../clients/client.service';
import { Program, ProgramService } from '../program.service';

interface Row {
  program: Program;
  clientName: string;
}

/** A template's copies: which clients have one, and a way to give the template to another client. */
@Component({
  selector: 'app-assigned-clients-panel',
  standalone: true,
  imports: [FormsModule, RouterLink, StatusChipComponent, ViewStateComponent],
  template: `
    <section class="card" aria-labelledby="assigned-title">
      <h2 id="assigned-title">Assigned clients</h2>
      <app-view-state
        [state]="state()"
        emptyMessage="No client has this template yet."
        (retry)="load()"
      >
        <ul>
          @for (row of rows(); track row.program.id) {
            <li data-testid="copy">
              <a [routerLink]="['/programs', row.program.id]">{{ row.clientName }}</a>
              <app-status-chip
                [kind]="row.program.status === 'active' ? 'on-track' : 'info'"
                [label]="row.program.status"
              />
            </li>
          }
        </ul>
      </app-view-state>

      <form (ngSubmit)="assign()" aria-label="Assign to a client" class="assign">
        <label>
          Client
          <select
            name="client"
            [ngModel]="selected()"
            (ngModelChange)="selected.set($event)"
            data-testid="client-select"
          >
            <option value="">Choose…</option>
            @for (client of available(); track client.id) {
              <option [value]="client.id">{{ client.user?.full_name }}</option>
            }
          </select>
        </label>
        <button type="submit" class="primary" [disabled]="!selected() || saving()">
          Assign a copy
        </button>
      </form>
      @if (notice()) {
        <p role="status" class="ok" data-testid="notice">{{ notice() }}</p>
      }
      @if (problem()) {
        <p role="alert" class="error" data-testid="problem">{{ problem() }}</p>
      }
    </section>
  `,
  styles: `
    .card {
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
      justify-content: space-between;
      align-items: center;
      font: var(--text-subhead);
    }
    li a {
      color: var(--color-accent);
    }
    .assign {
      display: flex;
      align-items: flex-end;
      gap: 12px;
    }
    label {
      display: flex;
      flex-direction: column;
      gap: 4px;
      flex: 1;
      font: var(--text-subhead);
      font-weight: 600;
    }
    select {
      min-height: 44px;
      padding: 0 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
      background: #fff;
    }
    .ok {
      font: var(--text-footnote);
      color: #17692f;
      margin: 0;
    }
    .error {
      font: var(--text-footnote);
      color: #b3261e;
      margin: 0;
    }
    button {
      min-height: 44px;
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
    button:disabled {
      opacity: 0.5;
      cursor: default;
    }
    button:focus-visible,
    select:focus-visible,
    a:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class AssignedClientsPanelComponent implements OnInit {
  private readonly programs = inject(ProgramService);
  private readonly clients = inject(ClientService);

  readonly templateId = input.required<string>();

  readonly state = signal<LoadState<Row[]>>({ status: 'loading' });
  readonly everyone = signal<Client[]>([]);
  readonly selected = signal('');
  readonly saving = signal(false);
  readonly notice = signal('');
  readonly problem = signal('');

  ngOnInit(): void {
    this.load();
  }

  rows(): Row[] {
    const state = this.state();
    return state.status === 'success' ? state.data : [];
  }

  /** Clients who do not have a copy of this template yet. */
  available(): Client[] {
    const have = new Set(this.rows().map((r) => r.program.client_id));
    return this.everyone().filter((c) => !have.has(c.id));
  }

  load(): void {
    this.state.set({ status: 'loading' });
    forkJoin([this.programs.list(), this.clients.list()]).subscribe({
      next: ([programs, clients]) => {
        this.everyone.set(clients);
        const names = new Map(clients.map((c) => [c.id, c.user?.full_name ?? 'Client']));
        const rows = programs
          .filter((p) => p.cloned_from === this.templateId() && !p.is_template)
          .map((program) => ({
            program,
            clientName: names.get(program.client_id ?? '') ?? 'Client',
          }));
        this.state.set(rows.length === 0 ? { status: 'empty' } : { status: 'success', data: rows });
      },
      error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
    });
  }

  assign(): void {
    const clientId = this.selected();
    if (!clientId) return;
    this.saving.set(true);
    this.problem.set('');
    this.notice.set('');
    this.programs.clone(this.templateId(), { client_id: clientId }).subscribe({
      next: (copy) => {
        this.saving.set(false);
        this.selected.set('');
        this.notice.set(`${copy.name} was copied as a draft. Open it to adjust it for the client.`);
        this.load();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        const failure = toAppError(error);
        this.problem.set(failure.details.fieldErrors?.[0]?.message ?? failure.message);
      },
    });
  }
}
