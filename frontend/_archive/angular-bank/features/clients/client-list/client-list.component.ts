import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ClientApiService } from '../../../core/api/client-api.service';
import { ES } from '../../../core/i18n/es';
import { Client, toBool } from '../../../core/models/models';
import { createListLoader } from '../../../core/state/load-state';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { StateHostComponent } from '../../../shared/ui/state-host.component';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';

@Component({
  selector: 'app-client-list',
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule, PageHeaderComponent, StateHostComponent, StatusChipComponent],
  template: `
    <app-page-header [title]="t.title">
      <a mat-flat-button routerLink="nuevo" data-testid="add-client">{{ t.new }}</a>
    </app-page-header>
    <mat-form-field class="w-full md:w-80">
      <mat-label>{{ t.search }}</mat-label>
      <input matInput [value]="search()" (input)="search.set($any($event.target).value)" />
    </mat-form-field>
    <app-state-host [state]="loader.state()" [emptyActionLabel]="t.new" (retry)="loader.load()" (emptyAction)="goNew()">
      <table class="hidden md:table w-full" aria-label="Clientes">
        <thead><tr><th scope="col" class="text-left">{{ f.name }}</th><th scope="col" class="text-left">{{ f.nationalId }}</th><th scope="col" class="text-left">{{ f.telephone }}</th><th scope="col" class="text-left">{{ f.active }}</th></tr></thead>
        <tbody>
          @for (c of filtered(); track c.id) {
            <tr class="min-h-[44px]">
              <td><a [routerLink]="[c.id]">{{ c.persona.nombre }}</a></td>
              <td>{{ c.persona.identificacion }}</td>
              <td>{{ c.persona.telefono }}</td>
              <td><app-status-chip [active]="isActive(c)" /></td>
            </tr>
          }
        </tbody>
      </table>
      <ul class="md:hidden list-none p-0 m-0">
        @for (c of filtered(); track c.id) {
          <li class="border border-border rounded-card p-4 mb-2">
            <a [routerLink]="[c.id]" class="font-medium">{{ c.persona.nombre }}</a>
            <div class="text-text-muted">{{ c.persona.identificacion }}</div>
          </li>
        }
      </ul>
    </app-state-host>
  `,
})
export class ClientListComponent implements OnInit {
  readonly t = ES.clients;
  readonly f = ES.fields;
  private readonly api = inject(ClientApiService);
  private readonly router = inject(Router);
  readonly loader = createListLoader(() => this.api.list());
  readonly search = signal('');
  readonly filtered = computed(() => {
    const state = this.loader.state();
    if (state.status !== 'success') return [] as Client[];
    const q = this.search().trim();
    return q ? state.data.filter((c) => c.persona.identificacion.includes(q)) : state.data;
  });

  ngOnInit() { this.loader.load(); }
  isActive(client: Client) { return toBool(client.estado); }
  goNew() { void this.router.navigate(['/clientes', 'nuevo']); }
}
