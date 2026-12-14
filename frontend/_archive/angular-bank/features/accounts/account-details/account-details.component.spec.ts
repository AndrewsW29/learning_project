import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AccountApiService } from '../../../core/api/account-api.service';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { AccountDetailsComponent } from './account-details.component';

const account = { id: 7, numero_cuenta: '478758', tipo_cuenta: 'Ahorro', saldo_inicial: 2000, identificacion_cliente: 1234, estado: 'true' as const };
const movement = (id: number, date: string, accountId = 7) => ({
  id, cuenta: { ...account, id: accountId }, tipo_movimiento: 'Deposito', cuenta_receptora: '1', tipo_cuenta_receptora: 'Ahorro', valor: id, fecha_transferencia: date,
});

function setup(movements: object[]) {
  TestBed.configureTestingModule({
    imports: [AccountDetailsComponent, NoopAnimationsModule],
    providers: [
      provideRouter([]),
      { provide: AccountApiService, useValue: { get: () => of(account) } },
      { provide: MovementApiService, useValue: { list: () => of(movements) } },
      { provide: MatDialog, useValue: { open: () => ({ afterClosed: () => of(false) }) } },
      { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '7' } } } },
    ],
  });
  const fixture = TestBed.createComponent(AccountDetailsComponent);
  fixture.detectChanges();
  return fixture;
}

describe('AccountDetailsComponent', () => {
  it('shows balance with two decimals', () => {
    expect((setup([]).nativeElement as HTMLElement).textContent).toContain('2,000.00');
  });

  it('lists only this account\'s movements, newest first, at most 10', () => {
    const many = Array.from({ length: 12 }, (_, i) => movement(i + 1, `2026-01-${String(i + 1).padStart(2, '0')} 10:00:00`));
    many.push(movement(99, '2026-02-01 10:00:00', 8)); // other account
    const fixture = setup(many);
    const recent = fixture.componentInstance.recent();
    expect(recent.length).toBe(10);
    expect(recent[0].id).toBe(12);
    expect(recent.every((m) => m.cuenta?.id === 7)).toBeTrue();
  });

  it('shows an empty state when there are no movements', () => {
    const fixture = setup([]);
    expect(fixture.componentInstance.movementsState().status).toBe('empty');
  });
});
