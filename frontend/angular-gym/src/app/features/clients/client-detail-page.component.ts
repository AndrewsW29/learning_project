import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { toAppError } from '../../core/error/error.interceptor';
import { LoadState } from '../../core/state/load-state';
import { ViewStateComponent } from '../../shared/ui/view-state.component';
import { ClientFormComponent } from './client-form.component';
import { Client, ClientService } from './client.service';
import { SafetyCardComponent } from './safety/safety-card.component';
import { ScreeningFormComponent } from './screening/screening-form.component';
import { StaffAssignmentsPanelComponent } from './staff-assignments/staff-assignments-panel.component';

/** Client detail shell: who they are and their profile. The tabs (training, nutrition, check-ins, notes) arrive with their stories. */
@Component({
  selector: 'app-client-detail-page',
  standalone: true,
  imports: [
    ClientFormComponent,
    RouterLink,
    SafetyCardComponent,
    ScreeningFormComponent,
    StaffAssignmentsPanelComponent,
    ViewStateComponent,
  ],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">
      <a routerLink="/clients">Clients</a> / {{ name() }}
    </nav>
    <h1>{{ name() }}</h1>
    <app-view-state
      [state]="state()"
      emptyMessage="We could not find that client."
      (retry)="load()"
    >
      @if (state().status === 'success') {
        <dl class="card" data-testid="summary">
          <div>
            <dt>Email</dt>
            <dd>{{ client()?.user?.email }}</dd>
          </div>
          <div>
            <dt>Date of birth</dt>
            <dd>{{ client()?.date_of_birth }}</dd>
          </div>
          <div>
            <dt>Sex used for calculations</dt>
            <dd>{{ client()?.sex_for_formulas }}</dd>
          </div>
          <div>
            <dt>Height</dt>
            <dd>{{ client()?.height_cm }} cm</dd>
          </div>
        </dl>
        <app-safety-card [clientId]="client()!.id" />
        <app-safety-card [clientId]="client()!.id" />
        <app-staff-assignments-panel [clientId]="client()!.id" />
        <app-screening-form [clientId]="client()!.id" />
        @if (!editing()) {
          <button type="button" data-testid="edit" (click)="editing.set(true)">Edit profile</button>
        } @else {
          <app-client-form
            [client]="client()"
            (saved)="saved($event)"
            (cancelled)="editing.set(false)"
          />
        }
      }
    </app-view-state>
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
      margin: 4px 0 16px;
    }
    .card {
      display: grid;
      gap: 8px;
      max-width: 520px;
      padding: 16px;
      margin: 0 0 16px;
      background: var(--color-card);
      border-radius: var(--radius-card);
    }
    dt {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    dd {
      margin: 0;
      font: var(--text-body);
    }
    button {
      min-height: 44px;
      padding: 0 18px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      background: #fff;
      font: var(--text-subhead);
      cursor: pointer;
    }
    button:focus-visible,
    a:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ClientDetailPageComponent implements OnInit {
  private readonly service = inject(ClientService);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  readonly state = signal<LoadState<Client>>({ status: 'loading' });
  readonly editing = signal(false);

  ngOnInit(): void {
    this.load();
  }

  client(): Client | null {
    const state = this.state();
    return state.status === 'success' ? state.data : null;
  }

  name(): string {
    return this.client()?.user?.full_name ?? 'Client';
  }

  load(): void {
    this.state.set({ status: 'loading' });
    this.service.get(this.id).subscribe({
      next: (client) => this.state.set({ status: 'success', data: client }),
      error: (error: unknown) => {
        const failure = toAppError(error);
        this.state.set(
          failure.kind === 'not-found' ? { status: 'empty' } : { status: 'error', error: failure },
        );
      },
    });
  }

  saved(client: Client): void {
    this.editing.set(false);
    this.state.set({ status: 'success', data: client });
  }
}
