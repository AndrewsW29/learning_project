import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { AccountApiService } from '../../../core/api/account-api.service';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { Account, Movement, toBool } from '../../../core/models/models';
import { LoadState } from '../../../core/state/load-state';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { StateHostComponent } from '../../../shared/ui/state-host.component';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { confirmDelete } from '../../../shared/ui/confirm';

/** Account details: owner, type, balance, status and the 10 most recent movements (newest first). */
@Component({
  selector: 'app-account-details',
  standalone: true,
  imports: [DecimalPipe, RouterLink, MatButtonModule, PageHeaderComponent, StateHostComponent, StatusChipComponent],
  template: `
    <app-page-header [title]="account()?.numero_cuenta ?? t.details">
      <a mat-stroked-button [routerLink]="['editar']">{{ c.edit }}</a>
      <button mat-flat-button color="warn" type="button" (click)="remove()" data-testid="delete">{{ c.delete }}</button>
    </app-page-header>
    <app-state-host [state]="state()" (retry)="load()">
      @if (account(); as a) {
        <dl class="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-2">
          <dt class="text-text-muted">{{ f.accountType }}</dt><dd>{{ a.tipo_cuenta }}</dd>
          <dt class="text-text-muted">{{ t.balance }}</dt><dd class="num">{{ a.saldo_inicial ?? 0 | number: '1.2-2' }}</dd>
          <dt class="text-text-muted">{{ f.clientId }}</dt><dd>{{ a.identificacion_cliente ?? '—' }}</dd>
          <dt class="text-text-muted">{{ f.active }}</dt><dd><app-status-chip [active]="active(a)" /></dd>
        </dl>
      }
    </app-state-host>
    <h2 class="text-lg font-medium mt-6">{{ t.recent }}</h2>
    <app-state-host [state]="movementsState()" (retry)="loadMovements()">
      <ul class="list-none p-0 m-0" data-testid="recent-movements">
        @for (m of recent(); track m.id) {
          <li class="flex justify-between border-b border-border py-2">
            <span>{{ m.tipo_movimiento }} · {{ m.fecha_transferencia }}</span>
            <span class="num">{{ m.valor ?? 0 | number: '1.2-2' }}</span>
          </li>
        }
      </ul>
    </app-state-host>
  `,
})
export class AccountDetailsComponent implements OnInit {
  readonly t = ES.accounts;
  readonly c = ES.common;
  readonly f = ES.fields;
  private readonly accounts = inject(AccountApiService);
  private readonly movements = inject(MovementApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);

  readonly account = signal<Account | null>(null);
  readonly state = signal<LoadState<Account>>({ status: 'loading' });
  readonly recent = signal<Movement[]>([]);
  readonly movementsState = signal<LoadState<Movement[]>>({ status: 'loading' });

  ngOnInit() { this.load(); this.loadMovements(); }
  active(a: Account) { return toBool(a.estado); }
  private id() { return Number(this.route.snapshot.paramMap.get('id')); }

  load() {
    this.state.set({ status: 'loading' });
    this.accounts.get(this.id()).subscribe({
      next: (a) => { this.account.set(a); this.state.set({ status: 'success', data: a }); },
      error: (e: unknown) => this.state.set({ status: 'error', error: toAppError(e) }),
    });
  }

  loadMovements() {
    this.movementsState.set({ status: 'loading' });
    this.movements.list().subscribe({
      next: (all) => {
        const own = all
          .filter((m) => m.cuenta?.id === this.id())
          .sort((a, b) => (b.fecha_transferencia ?? '').localeCompare(a.fecha_transferencia ?? ''))
          .slice(0, 10);
        this.recent.set(own);
        this.movementsState.set(own.length ? { status: 'success', data: own } : { status: 'empty' });
      },
      error: (e: unknown) => this.movementsState.set({ status: 'error', error: toAppError(e) }),
    });
  }

  async remove() {
    const account = this.account();
    if (!account?.id) return;
    if (!(await confirmDelete(this.dialog, this.t.deleteTitle, this.t.deleteMessage(account.numero_cuenta)))) return;
    this.accounts.delete(account.id).subscribe(() => void this.router.navigate(['/cuentas']));
  }
}
