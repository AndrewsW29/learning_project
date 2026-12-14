import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { ClientApiService } from '../../../core/api/client-api.service';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { Client, toBool } from '../../../core/models/models';
import { LoadState } from '../../../core/state/load-state';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { StateHostComponent } from '../../../shared/ui/state-host.component';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { confirmDelete } from '../../../shared/ui/confirm';

@Component({
  selector: 'app-client-detail',
  standalone: true,
  imports: [RouterLink, MatButtonModule, PageHeaderComponent, StateHostComponent, StatusChipComponent],
  template: `
    <app-page-header [title]="name()">
      <a mat-stroked-button [routerLink]="['editar']">{{ c.edit }}</a>
      <button mat-flat-button color="warn" type="button" (click)="remove()" data-testid="delete">{{ c.delete }}</button>
    </app-page-header>
    <app-state-host [state]="state()" (retry)="load()">
      @if (client(); as cl) {
        <dl class="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-2">
          <dt class="text-text-muted">{{ f.name }}</dt><dd>{{ cl.persona.nombre }}</dd>
          <dt class="text-text-muted">{{ f.gender }}</dt><dd>{{ cl.persona.genero }}</dd>
          <dt class="text-text-muted">{{ f.age }}</dt><dd>{{ cl.persona.edad }}</dd>
          <dt class="text-text-muted">{{ f.nationalId }}</dt><dd>{{ cl.persona.identificacion }}</dd>
          <dt class="text-text-muted">{{ f.address }}</dt><dd>{{ cl.persona.direccion }}</dd>
          <dt class="text-text-muted">{{ f.telephone }}</dt><dd>{{ cl.persona.telefono }}</dd>
          <dt class="text-text-muted">{{ f.active }}</dt><dd><app-status-chip [active]="active(cl)" /></dd>
        </dl>
      }
    </app-state-host>
    @if (deleteError(); as e) { <p role="alert" class="text-danger">{{ e.message }}</p> }
  `,
})
export class ClientDetailComponent implements OnInit {
  readonly c = ES.common;
  readonly f = ES.fields;
  private readonly api = inject(ClientApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);

  readonly state = signal<LoadState<Client>>({ status: 'loading' });
  readonly client = signal<Client | null>(null);
  readonly deleteError = signal<AppError | null>(null);

  ngOnInit() { this.load(); }
  name() { return this.client()?.persona.nombre ?? ''; }
  active(client: Client) { return toBool(client.estado); }

  load() {
    this.state.set({ status: 'loading' });
    this.api.get(Number(this.route.snapshot.paramMap.get('id'))).subscribe({
      next: (client) => { this.client.set(client); this.state.set({ status: 'success', data: client }); },
      error: (e: unknown) => this.state.set({ status: 'error', error: toAppError(e) }),
    });
  }

  async remove() {
    const client = this.client();
    if (!client?.id) return;
    // Confirmation names the client (spec FR-007).
    if (!(await confirmDelete(this.dialog, ES.clients.deleteTitle, ES.clients.deleteMessage(client.persona.nombre)))) return;
    this.api.delete(client.id).subscribe({
      next: () => void this.router.navigate(['/clientes']),
      error: (e: unknown) => this.deleteError.set(toAppError(e)),
    });
  }
}
