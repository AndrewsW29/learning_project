import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ClientApiService } from '../../../core/api/client-api.service';
import { AppError } from '../../../core/error/app-error';
import { toAppError } from '../../../core/error/error.interceptor';
import { ES } from '../../../core/i18n/es';
import { Client, GENDERS, toBool } from '../../../core/models/models';
import { BackendRules, firstError } from '../../../shared/validators/backend-rules';
import { PageHeaderComponent } from '../../../shared/ui/page-header.component';

/** Create / edit client. Constraints cite data-model.md Client.persona.*, Client.contraseña, Client.estado. */
@Component({
  selector: 'app-client-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatCheckboxModule, MatFormFieldModule, MatInputModule, MatSelectModule, PageHeaderComponent],
  template: `
    <app-page-header [title]="editingId() ? t.edit : t.new" />
    <form [formGroup]="form" (ngSubmit)="submit()" class="grid gap-2 max-w-xl" novalidate>
      <mat-form-field><mat-label>{{ f.name }}</mat-label><input matInput formControlName="nombre" autocomplete="off" /><mat-error>{{ err('nombre') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.gender }}</mat-label>
        <mat-select formControlName="genero">@for (g of genders; track g) { <mat-option [value]="g">{{ g }}</mat-option> }</mat-select>
        <mat-error>{{ err('genero') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.age }}</mat-label><input matInput formControlName="edad" inputmode="numeric" /><mat-error>{{ err('edad') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.nationalId }}</mat-label><input matInput formControlName="identificacion" /><mat-error>{{ err('identificacion') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.address }}</mat-label><input matInput formControlName="direccion" /><mat-error>{{ err('direccion') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.telephone }}</mat-label><input matInput formControlName="telefono" inputmode="tel" /><mat-error>{{ err('telefono') }}</mat-error></mat-form-field>
      <mat-form-field><mat-label>{{ f.password }}</mat-label><input matInput type="password" formControlName="password" autocomplete="new-password" /><mat-error>{{ err('password') }}</mat-error></mat-form-field>
      <mat-checkbox formControlName="estado">{{ f.active }}</mat-checkbox>
      @if (submitError(); as e) { <p role="alert" class="text-danger m-0">{{ e.message }}</p> }
      <div class="flex gap-2">
        <button mat-flat-button type="submit" [disabled]="saving()" data-testid="save">{{ c.save }}</button>
        <a mat-stroked-button routerLink="/clientes">{{ c.cancel }}</a>
      </div>
    </form>
  `,
})
export class ClientFormComponent implements OnInit {
  readonly t = ES.clients;
  readonly f = ES.fields;
  readonly c = ES.common;
  readonly genders = GENDERS;
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly api = inject(ClientApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly snack = inject(MatSnackBar);

  readonly editingId = signal<number | null>(null);
  readonly saving = signal(false);
  readonly submitError = signal<AppError | null>(null);

  readonly form = this.fb.group({
    nombre: ['', BackendRules.name()],
    genero: ['', BackendRules.gender()],
    edad: ['', BackendRules.age()],
    identificacion: ['', BackendRules.nationalId()],
    direccion: ['', BackendRules.address()],
    telefono: ['', BackendRules.telephone()],
    password: ['', BackendRules.password()],
    estado: [true],
  });

  ngOnInit() {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.editingId.set(Number(id));
    this.api.get(Number(id)).subscribe({
      next: (client) => this.form.patchValue({
        nombre: client.persona.nombre, genero: client.persona.genero, edad: String(client.persona.edad),
        identificacion: client.persona.identificacion, direccion: client.persona.direccion,
        telefono: client.persona.telefono, password: client.contraseña ?? '', estado: toBool(client.estado),
      }),
      error: (e: unknown) => this.submitError.set(toAppError(e)),
    });
  }

  err(name: string) { return firstError(this.form.get(name)); }

  toClient(): Client {
    const v = this.form.getRawValue();
    return {
      id: this.editingId() ?? undefined,
      persona: { nombre: v.nombre, genero: v.genero, edad: Number(v.edad), identificacion: v.identificacion, direccion: v.direccion, telefono: v.telefono },
      contraseña: v.password,
      estado: v.estado,
    };
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.submitError.set(null);
    const id = this.editingId();
    const request = id ? this.api.update(id, this.toClient()) : this.api.create(this.toClient());
    request.subscribe({
      next: () => { this.snack.open(ES.common.saved, undefined, { duration: 3000 }); void this.router.navigate(['/clientes']); },
      error: (e: unknown) => { this.saving.set(false); this.submitError.set(toAppError(e)); },
    });
  }
}
