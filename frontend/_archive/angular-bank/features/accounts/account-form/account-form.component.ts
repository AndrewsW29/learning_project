import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { AccountApiService } from '../../../core/api/account-api.service';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { ACCOUNT_TYPES, Account, toBool } from '../../../core/models/models';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';
import { BackendRules, firstError } from '../../../shared/validators/backend-rules';

/** Account.numero_cuenta, Account.tipo_cuenta, Account.saldo_inicial, Account.estado, Account.identificacion_cliente */
@Component({
  selector: 'app-account-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatCheckboxModule, MatFormFieldModule, MatInputModule, MatSelectModule, PageHeaderComponent],
  template: `
    <app-page-header [title]="editingId() ? t.edit : t.new" />
    <form [formGroup]="form" (ngSubmit)="submit()" class="grid gap-2 max-w-xl" novalidate>
      <mat-form-field><mat-label>{{ f.accountNumber }}</mat-label><input matInput formControlName="numero_cuenta" /><mat-error>{{ err('numero_cuenta') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.accountType }}</mat-label>
        <mat-select formControlName="tipo_cuenta">@for (x of types; track x) { <mat-option [value]="x">{{ x }}</mat-option> }</mat-select>
        <mat-error>{{ err('tipo_cuenta') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.initialBalance }}</mat-label><input matInput formControlName="saldo_inicial" inputmode="decimal" /><mat-error>{{ err('saldo_inicial') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.clientId }}</mat-label><input matInput formControlName="identificacion_cliente" inputmode="numeric" /><mat-error>{{ err('identificacion_cliente') }}</mat-error></mat-form-field>
      <mat-checkbox formControlName="estado">{{ f.active }}</mat-checkbox>
      @if (submitError(); as e) { <p role="alert" class="text-danger m-0">{{ e.message }}</p> }
      <div class="flex gap-2">
        <button mat-flat-button type="submit" [disabled]="saving()" data-testid="save">{{ c.save }}</button>
        <a mat-stroked-button routerLink="/cuentas">{{ c.cancel }}</a>
      </div>
    </form>
  `,
})
export class AccountFormComponent implements OnInit {
  readonly t = ES.accounts;
  readonly f = ES.fields;
  readonly c = ES.common;
  readonly types = ACCOUNT_TYPES;
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(AccountApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly snack = inject(MatSnackBar);

  readonly editingId = signal<number | null>(null);
  readonly saving = signal(false);
  readonly submitError = signal<AppError | null>(null);

  readonly form = this.fb.group({
    numero_cuenta: ['', BackendRules.accountNumber()],
    tipo_cuenta: ['', BackendRules.accountType()],
    saldo_inicial: ['', BackendRules.initialBalance()],
    identificacion_cliente: ['', BackendRules.clientNationalId()],
    estado: [true],
  });

  ngOnInit() {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.editingId.set(Number(id));
    this.api.get(Number(id)).subscribe({
      next: (a) => this.form.patchValue({
        numero_cuenta: a.numero_cuenta, tipo_cuenta: a.tipo_cuenta, saldo_inicial: String(a.saldo_inicial ?? ''),
        identificacion_cliente: String(a.identificacion_cliente ?? ''), estado: toBool(a.estado),
      }),
      error: (e: unknown) => this.submitError.set(toAppError(e)),
    });
  }

  err(name: string) { return firstError(this.form.get(name)); }

  toAccount(): Account {
    const v = this.form.getRawValue();
    return {
      id: this.editingId() ?? undefined,
      numero_cuenta: v.numero_cuenta,
      tipo_cuenta: v.tipo_cuenta,
      saldo_inicial: Number(v.saldo_inicial.replace(',', '.')),
      identificacion_cliente: Number(v.identificacion_cliente),
      estado: v.estado,
    };
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.submitError.set(null);
    const id = this.editingId();
    const request = id ? this.api.update(id, this.toAccount()) : this.api.create(this.toAccount());
    request.subscribe({
      next: () => { this.snack.open(ES.common.saved, undefined, { duration: 3000 }); void this.router.navigate(['/cuentas']); },
      error: (e: unknown) => { this.saving.set(false); this.submitError.set(toAppError(e)); },
    });
  }
}
