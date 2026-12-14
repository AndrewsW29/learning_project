import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { AccountApiService } from '../../../core/api/account-api.service';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { Account, toBool } from '../../../core/models/models';
import { createListLoader } from '../../../core/state/load-state';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { StateHostComponent } from '../../../shared/ui/state-host.component';
import { StatusChipComponent } from '../../../shared/ui/status-chip.component';
import { confirmDelete } from '../../../shared/ui/confirm';

@Component({
  selector: 'app-account-list',
  standalone: true,
  imports: [DecimalPipe, RouterLink, MatButtonModule, MatIconModule, PageHeaderComponent, StateHostComponent, StatusChipComponent],
  template: `
    <app-page-header [title]="t.title">
      <a mat-flat-button routerLink="nueva" data-testid="add-account">{{ t.new }}</a>
    </app-page-header>
    <app-state-host [state]="loader.state()" [emptyActionLabel]="t.new" (retry)="loader.load()" (emptyAction)="goNew()">
      <ul class="list-none p-0 m-0">
        @for (a of items(); track a.id) {
          <li class="flex items-center justify-between gap-2 border border-border rounded-card p-4 mb-2 min-h-[44px]">
            <a [routerLink]="[a.id]" class="no-underline text-text">
              <span class="font-medium">{{ a.numero_cuenta }}</span>
              <span class="text-text-muted"> · {{ a.tipo_cuenta }}</span>
            </a>
            <span class="num">{{ a.saldo_inicial ?? 0 | number: '1.2-2' }}</span>
            <app-status-chip [active]="isActive(a)" />
            <button mat-icon-button type="button" [attr.aria-label]="c.delete + ' ' + a.numero_cuenta" (click)="remove(a)"><mat-icon>delete</mat-icon></button>
          </li>
        }
      </ul>
      @if (deleteError(); as e) { <p role="alert" class="text-danger">{{ e.message }}</p> }
    </app-state-host>
  `,
})
export class AccountListComponent implements OnInit {
  readonly t = ES.accounts;
  readonly c = ES.common;
  private readonly api = inject(AccountApiService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  readonly loader = createListLoader(() => this.api.list());
  readonly deleteError = signal<AppError | null>(null);

  ngOnInit() { this.loader.load(); }
  items(): Account[] { const s = this.loader.state(); return s.status === 'success' ? s.data : []; }
  isActive(a: Account) { return toBool(a.estado); }
  goNew() { void this.router.navigate(['/cuentas', 'nueva']); }

  async remove(account: Account) {
    if (!account.id) return;
    // Confirmation names the account (spec FR-007).
    if (!(await confirmDelete(this.dialog, this.t.deleteTitle, this.t.deleteMessage(account.numero_cuenta)))) return;
    this.api.delete(account.id).subscribe({
      next: () => this.loader.load(),
      error: (e: unknown) => this.deleteError.set(toAppError(e)),
    });
  }
}
