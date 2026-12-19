import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { createListLoader } from '../../core/state/load-state';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../shared/ui/view-state.component';
import { ClientFormComponent } from './client-form.component';
import { Client, ClientService } from './client.service';

/** Clients list with search and a new-client form (board: web-clients). */
@Component({
  selector: 'app-clients-page',
  standalone: true,
  imports: [ClientFormComponent, RouterLink, StatusChipComponent, ViewStateComponent],
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / Clients</nav>
    <div class="head">
      <h1>Clients</h1>
      <button type="button" class="primary" data-testid="new-client" (click)="showForm.set(true)">
        New client
      </button>
    </div>
    <input
      type="search"
      aria-label="Search clients"
      placeholder="Search by name or email"
      class="search"
      data-testid="search"
      (input)="search($any($event.target).value)"
    />

    <app-view-state
      [state]="loader.state()"
      emptyMessage="No clients yet."
      emptyActionLabel="Add client"
      (emptyAction)="showForm.set(true)"
      (retry)="reload()"
    >
      <table>
        <thead>
          <tr>
            <th scope="col">Client</th>
            <th scope="col">Status</th>
            <th scope="col">Staff</th>
          </tr>
        </thead>
        <tbody>
          @for (client of clients(); track client.id) {
            <tr data-testid="client-row">
              <td>
                <a [routerLink]="['/clients', client.id]"
                  ><strong>{{ client.user?.full_name }}</strong></a
                >
                <div class="hint">{{ client.user?.email }}</div>
              </td>
              <td>
                <app-status-chip
                  [kind]="client.membership_status === 'active' ? 'on-track' : 'attention'"
                  [label]="client.membership_status ?? ''"
                />
              </td>
              <td>{{ staffNames(client) }}</td>
            </tr>
          }
        </tbody>
      </table>
    </app-view-state>

    @if (notice()) {
      <p role="status" class="ok" data-testid="notice">{{ notice() }}</p>
    }
    @if (showForm()) {
      <app-client-form (saved)="created($event)" (cancelled)="showForm.set(false)" />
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
    td a {
      color: var(--color-accent);
      text-decoration: none;
    }
    .hint {
      font: var(--text-footnote);
      color: var(--color-secondary);
    }
    .ok {
      font: var(--text-footnote);
      color: #17692f;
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
    input:focus-visible,
    a:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
  `,
})
export class ClientsPageComponent implements OnInit {
  private readonly service = inject(ClientService);
  private query = '';

  readonly loader = createListLoader(() => this.service.list(this.query));
  readonly showForm = signal(false);
  readonly notice = signal('');

  ngOnInit(): void {
    this.loader.load();
  }

  clients(): Client[] {
    const state = this.loader.state();
    return state.status === 'success' ? state.data : [];
  }

  staffNames(client: Client): string {
    return client.assigned_staff?.map((s) => s.full_name).join(', ') || '—';
  }

  search(value: string): void {
    this.query = value;
    this.loader.load();
  }

  reload(): void {
    this.loader.load();
  }

  created(client: Client): void {
    this.showForm.set(false);
    this.notice.set(`${client.user?.full_name ?? 'Client'} was added.`);
    this.loader.load();
  }
}
