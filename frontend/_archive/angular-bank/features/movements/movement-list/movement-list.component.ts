import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { Movement } from '../../../core/models/models';
import { createListLoader } from '../../../core/state/load-state';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { StateHostComponent } from '../../../shared/ui/state-host.component';
import { confirmDelete } from '../../../shared/ui/confirm';

@Component({
  selector: 'app-movement-list',
  standalone: true,
  imports: [DecimalPipe, RouterLink, MatButtonModule, MatIconModule, PageHeaderComponent, StateHostComponent],
  template: `
    <app-page-header [title]="t.title">
      <a mat-flat-button routerLink="nuevo" data-testid="add-movement">{{ t.new }}</a>
    </app-page-header>
    <app-state-host [state]="loader.state()" [emptyActionLabel]="t.new" (retry)="loader.load()" (emptyAction)="goNew()">
      <ul class="list-none p-0 m-0">
        @for (m of items(); track m.id) {
          <li class="flex items-center justify-between gap-2 border border-border rounded-card p-4 mb-2 min-h-[44px]">
            <a [routerLink]="[m.id]" class="no-underline text-text">
              <span class="font-medium">{{ m.tipo_movimiento }}</span>
              <span class="text-text-muted"> · {{ m.cuenta_receptora }}</span>
            </a>
            <span class="num">{{ m.valor ?? 0 | number: '1.2-2' }}</span>
            <button mat-icon-button type="button" [attr.aria-label]="c.delete + ' ' + m.cuenta_receptora" (click)="remove(m)"><mat-icon>delete</mat-icon></button>
          </li>
        }
      </ul>
      @if (deleteError(); as e) { <p role="alert" class="text-danger">{{ e.message }}</p> }
    </app-state-host>
  `,
})
export class MovementListComponent implements OnInit {
  readonly t = ES.movements;
  readonly c = ES.common;
  private readonly api = inject(MovementApiService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  readonly loader = createListLoader(() => this.api.list());
  readonly deleteError = signal<AppError | null>(null);

  ngOnInit() { this.loader.load(); }
  items(): Movement[] { const s = this.loader.state(); return s.status === 'success' ? s.data : []; }
  goNew() { void this.router.navigate(['/movimientos', 'nuevo']); }

  async remove(movement: Movement) {
    if (!movement.id) return;
    // Confirmation names the movement by its receiver account (spec FR-007).
    if (!(await confirmDelete(this.dialog, this.t.deleteTitle, this.t.deleteMessage(movement.cuenta_receptora)))) return;
    this.api.delete(movement.id).subscribe({
      next: () => this.loader.load(),
      error: (e: unknown) => this.deleteError.set(toAppError(e)),
    });
  }
}
