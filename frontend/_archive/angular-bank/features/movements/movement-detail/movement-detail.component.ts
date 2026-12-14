import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { Movement } from '../../../core/models/models';
import { LoadState } from '../../../core/state/load-state';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { StateHostComponent } from '../../../shared/ui/state-host.component';
import { confirmDelete } from '../../../shared/ui/confirm';

@Component({
  selector: 'app-movement-detail',
  standalone: true,
  imports: [DecimalPipe, RouterLink, MatButtonModule, PageHeaderComponent, StateHostComponent],
  template: `
    <app-page-header [title]="movement()?.tipo_movimiento ?? t.title">
      <a mat-stroked-button [routerLink]="['editar']">{{ c.edit }}</a>
      <button mat-flat-button color="warn" type="button" (click)="remove()" data-testid="delete">{{ c.delete }}</button>
    </app-page-header>
    <app-state-host [state]="state()" (retry)="load()">
      @if (movement(); as m) {
        <dl class="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-2">
          <dt class="text-text-muted">{{ f.sourceAccount }}</dt><dd>{{ m.cuenta?.numero_cuenta ?? '—' }}</dd>
          <dt class="text-text-muted">{{ f.receiverAccount }}</dt><dd>{{ m.cuenta_receptora }}</dd>
          <dt class="text-text-muted">{{ f.receiverType }}</dt><dd>{{ m.tipo_cuenta_receptora }}</dd>
          <dt class="text-text-muted">{{ f.amount }}</dt><dd class="num">{{ m.valor ?? 0 | number: '1.2-2' }}</dd>
          <dt class="text-text-muted">{{ f.date }}</dt><dd>{{ m.fecha_transferencia ?? '—' }}</dd>
        </dl>
      }
    </app-state-host>
  `,
})
export class MovementDetailComponent implements OnInit {
  readonly t = ES.movements;
  readonly c = ES.common;
  readonly f = ES.fields;
  private readonly api = inject(MovementApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);

  readonly movement = signal<Movement | null>(null);
  readonly state = signal<LoadState<Movement>>({ status: 'loading' });

  ngOnInit() { this.load(); }

  load() {
    this.state.set({ status: 'loading' });
    this.api.get(Number(this.route.snapshot.paramMap.get('id'))).subscribe({
      next: (m) => { this.movement.set(m); this.state.set({ status: 'success', data: m }); },
      error: (e: unknown) => this.state.set({ status: 'error', error: toAppError(e) }),
    });
  }

  async remove() {
    const movement = this.movement();
    if (!movement?.id) return;
    if (!(await confirmDelete(this.dialog, this.t.deleteTitle, this.t.deleteMessage(movement.cuenta_receptora)))) return;
    this.api.delete(movement.id).subscribe(() => void this.router.navigate(['/movimientos']));
  }
}
