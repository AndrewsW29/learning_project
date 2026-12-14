import { TestBed } from '@angular/core/testing';
import { provideNativeDateAdapter } from '@angular/material/core';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AccountApiService } from '../../../core/api/account-api.service';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { AppError } from '../../../core/error/app-error';
import { MovementFormComponent } from './movement-form.component';

const account = { id: 7, numero_cuenta: '478758', tipo_cuenta: 'Ahorro', saldo_inicial: 2000 };

function setup(movementApi: object = {}) {
  TestBed.configureTestingModule({
    imports: [MovementFormComponent, NoopAnimationsModule],
    providers: [
      provideRouter([]), provideNativeDateAdapter(),
      { provide: MovementApiService, useValue: movementApi },
      { provide: AccountApiService, useValue: { list: () => of([account]) } },
    ],
  });
  const fixture = TestBed.createComponent(MovementFormComponent);
  fixture.detectChanges();
  return fixture.componentInstance;
}

const valid = { cuenta: 7, tipo_movimiento: 'Transferencia', cuenta_receptora: '225487', tipo_cuenta_receptora: 'Corriente', valor: '150,5', fecha: new Date(2026, 0, 15, 10, 30, 0) };

describe('MovementFormComponent', () => {
  it('requires a source account and the backend value sets', () => {
    const component = setup();
    component.form.patchValue({ tipo_movimiento: 'Retiro', tipo_cuenta_receptora: 'Plazo' });
    component.form.markAllAsTouched();
    expect(component.form.get('cuenta')!.invalid).toBeTrue();
    expect(component.err('tipo_movimiento')).toBeTruthy();
    expect(component.err('tipo_cuenta_receptora')).toBeTruthy();
  });

  it('does not submit when invalid', () => {
    const create = jasmine.createSpy('create');
    setup({ create }).submit();
    expect(create).not.toHaveBeenCalled();
  });

  it('sends the backend date format and numeric amount', () => {
    const create = jasmine.createSpy('create').and.returnValue(of({}));
    const component = setup({ create });
    component.form.setValue(valid);
    component.submit();
    const sent = create.calls.mostRecent().args[0];
    expect(sent.valor).toBe(150.5);
    expect(sent.fecha_transferencia).toBe('2026-01-15 10:30:00');
    expect(sent.cuenta.id).toBe(7);
  });

  it('shows the backend message when the movement is rejected', () => {
    const create = jasmine.createSpy('create').and.returnValue(throwError(() => new AppError('validation', 'Saldo no disponible')));
    const component = setup({ create });
    component.form.setValue(valid);
    component.submit();
    expect(component.submitError()?.message).toBe('Saldo no disponible');
  });
});
