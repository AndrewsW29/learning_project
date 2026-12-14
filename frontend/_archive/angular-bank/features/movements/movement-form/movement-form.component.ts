import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { AccountApiService } from '../../../core/api/account-api.service';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { ACCOUNT_TYPES, Account, MOVEMENT_TYPES, Movement, formatBackendDate } from '../../../core/models/models';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { BackendRules, firstError } from '../../../shared/validators/backend-rules';

/** Movement.tipo_movimiento, Movement.cuenta_receptora, Movement.tipo_cuenta_receptora, Movement.valor, Movement.fecha_transferencia */
@Component({
  selector: 'app-movement-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatDatepickerModule, MatFormFieldModule, MatInputModule, MatSelectModule, PageHeaderComponent],
  template: `
    <app-page-header [title]="editingId() ? t.edit : t.new" />
    <form [formGroup]="form" (ngSubmit)="submit()" class="grid gap-2 max-w-xl" novalidate>
      <mat-form-field><mat-label>{{ f.sourceAccount }}</mat-label>
        <mat-select formControlName="cuenta">@for (a of accounts(); track a.id) { <mat-option [value]="a.id">{{ a.numero_cuenta }}</mat-option> }</mat-select>
        <mat-error>{{ err('cuenta') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.movementType }}</mat-label>
        <mat-select formControlName="tipo_movimiento">@for (x of movementTypes; track x) { <mat-option [value]="x">{{ x }}</mat-option> }</mat-select>
        <mat-error>{{ err('tipo_movimiento') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.receiverAccount }}</mat-label><input matInput formControlName="cuenta_receptora" /><mat-error>{{ err('cuenta_receptora') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.receiverType }}</mat-label>
        <mat-select formControlName="tipo_cuenta_receptora">@for (x of accountTypes; track x) { <mat-option [value]="x">{{ x }}</mat-option> }</mat-select>
        <mat-error>{{ err('tipo_cuenta_receptora') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.amount }}</mat-label><input matInput formControlName="valor" inputmode="decimal" /><mat-error>{{ err('valor') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.date }}</mat-label>
        <input matInput [matDatepicker]="picker" formControlName="fecha" /><mat-datepicker #picker /></mat-form-field>
      @if (submitError(); as e) { <p role="alert" class="text-danger m-0">{{ e.message }}</p> }
      <div class="flex gap-2">
        <button mat-flat-button type="submit" [disabled]="saving()" data-testid="save">{{ c.save }}</button>
        <a mat-stroked-button routerLink="/movimientos">{{ c.cancel }}</a>
      </div>
    </form>
  `,
})
export class MovementFormComponent implements OnInit {
  readonly t = ES.movements;
  readonly f = ES.fields;
  readonly c = ES.common;
  readonly movementTypes = MOVEMENT_TYPES;
  readonly accountTypes = ACCOUNT_TYPES;
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly movements = inject(MovementApiService);
  private readonly accountApi = inject(AccountApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly snack = inject(MatSnackBar);

  readonly accounts = signal<Account[]>([]);
  readonly editingId = signal<number | null>(null);
  readonly saving = signal(false);
  readonly submitError = signal<AppError | null>(null);

  readonly form = this.fb.group({
    cuenta: [null as number | null, Validators.required],
    tipo_movimiento: ['', BackendRules.movementType()],
    cuenta_receptora: ['', BackendRules.receiverAccount()],
    tipo_cuenta_receptora: ['', BackendRules.receiverAccountType()],
    valor: ['', BackendRules.amount()],
    fecha: [new Date()],
  });

  ngOnInit() {
    this.accountApi.list().subscribe({ next: (a) => this.accounts.set(a), error: (e: unknown) => this.submitError.set(toAppError(e)) });
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.editingId.set(Number(id));
    this.movements.get(Number(id)).subscribe((m) => this.form.patchValue({
      cuenta: m.cuenta?.id ?? null, tipo_movimiento: m.tipo_movimiento, cuenta_receptora: m.cuenta_receptora,
      tipo_cuenta_receptora: m.tipo_cuenta_receptora, valor: String(m.valor ?? ''),
    }));
  }

  err(name: string) { return firstError(this.form.get(name)); }

  toMovement(): Movement {
    const v = this.form.getRawValue();
    return {
      id: this.editingId() ?? undefined,
      cuenta: this.accounts().find((a) => a.id === v.cuenta),
      tipo_movimiento: v.tipo_movimiento,
      cuenta_receptora: v.cuenta_receptora,
      tipo_cuenta_receptora: v.tipo_cuenta_receptora,
      valor: Number(v.valor.replace(',', '.')),
      fecha_transferencia: formatBackendDate(v.fecha ?? new Date()),
    };
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.submitError.set(null);
    const id = this.editingId();
    const request = id ? this.movements.update(id, this.toMovement()) : this.movements.create(this.toMovement());
    request.subscribe({
      next: () => { this.snack.open(ES.common.saved, undefined, { duration: 3000 }); void this.router.navigate(['/movimientos']); },
      error: (e: unknown) => { this.saving.set(false); this.submitError.set(toAppError(e)); },
    });
  }
}
