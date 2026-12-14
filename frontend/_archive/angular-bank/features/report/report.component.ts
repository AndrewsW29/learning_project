import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MovementApiService } from '../../core/api/movement-api.service';
import { toAppError } from '../../core/error/error.interceptor';
import { ES } from '../../core/i18n/es';
import { Movement } from '../../core/models/models';
import { LoadState } from '../../core/state/load-state';
import { EmptyStateComponent } from '../../shared/ui/empty-state.component';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';
import { ServiceUnavailableComponent } from '../../shared/ui/service-unavailable.component';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

/** Movement report for a date range (GET /api/movimientos/reporte). */
@Component({
  selector: 'app-report',
  standalone: true,
  imports: [DecimalPipe, ReactiveFormsModule, MatButtonModule, MatDatepickerModule, MatFormFieldModule, PageHeaderComponent, EmptyStateComponent, ServiceUnavailableComponent, SkeletonComponent],
  template: `
    <app-page-header [title]="t.title" />
    <form [formGroup]="range" (ngSubmit)="run()" class="flex flex-wrap items-start gap-2" novalidate>
      <mat-form-field>
        <mat-label>{{ t.from }} – {{ t.to }}</mat-label>
        <mat-date-range-input [rangePicker]="picker">
          <input matStartDate formControlName="start" [placeholder]="t.from" />
          <input matEndDate formControlName="end" [placeholder]="t.to" />
        </mat-date-range-input>
        <mat-datepicker-toggle matIconSuffix [for]="picker" />
        <mat-date-range-picker #picker />
      </mat-form-field>
      <button mat-flat-button type="submit" class="mt-2" data-testid="run-report">{{ t.run }}</button>
    </form>
    @if (rangeError()) { <p role="alert" class="text-danger">{{ rangeError() }}</p> }
    @switch (state()?.status) {
      @case ('loading') { <app-skeleton [count]="4" /> }
      @case ('empty') { <p data-testid="report-empty">{{ t.empty }}</p> }
      @case ('error') { @if (errorOf(); as error) { <app-service-unavailable [error]="error" (retry)="run()" /> } }
      @case ('success') {
        <ul class="list-none p-0 m-0" data-testid="report-rows">
          @for (m of rows(); track m.id) {
            <li class="flex justify-between border-b border-border py-2">
              <span>{{ m.tipo_movimiento }} · {{ m.cuenta_receptora }} · {{ m.fecha_transferencia }}</span>
              <span class="num">{{ m.valor ?? 0 | number: '1.2-2' }}</span>
            </li>
          }
        </ul>
      }
    }
  `,
})
export class ReportComponent {
  readonly t = ES.report;
  private readonly api = inject(MovementApiService);

  readonly range = new FormGroup({
    start: new FormControl<Date | null>(new Date()),
    end: new FormControl<Date | null>(new Date()),
  });
  readonly state = signal<LoadState<Movement[]> | null>(null);
  readonly rangeError = signal<string | null>(null);
  readonly rows = signal<Movement[]>([]);

  errorOf() { const s = this.state(); return s?.status === 'error' ? s.error : null; }

  run() {
    const { start, end } = this.range.getRawValue();
    if (!start || !end) return;
    if (start > end) { this.rangeError.set(this.t.invertedRange); return; }
    this.rangeError.set(null);
    this.state.set({ status: 'loading' });
    this.api.report(start, end).subscribe({
      next: (items) => {
        this.rows.set(items);
        this.state.set(items.length ? { status: 'success', data: items } : { status: 'empty' });
      },
      error: (e: unknown) => this.state.set({ status: 'error', error: toAppError(e) }),
    });
  }
}
