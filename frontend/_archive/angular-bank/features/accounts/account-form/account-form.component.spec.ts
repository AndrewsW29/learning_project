import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AccountApiService } from '../../../core/api/account-api.service';
import { AccountFormComponent } from './account-form.component';

function setup(api: object = {}) {
  TestBed.configureTestingModule({
    imports: [AccountFormComponent, NoopAnimationsModule],
    providers: [provideRouter([]), { provide: AccountApiService, useValue: api }],
  });
  const fixture = TestBed.createComponent(AccountFormComponent);
  fixture.detectChanges();
  return fixture.componentInstance;
}

describe('AccountFormComponent', () => {
  it('rejects an account type outside Ahorro/Corriente', () => {
    const component = setup();
    component.form.get('tipo_cuenta')!.setValue('Plazo');
    component.form.get('tipo_cuenta')!.markAsTouched();
    expect(component.err('tipo_cuenta')).toBeTruthy();
  });

  it('does not submit when invalid', () => {
    const create = jasmine.createSpy('create');
    setup({ create }).submit();
    expect(create).not.toHaveBeenCalled();
  });

  it('submits the Spanish payload with numeric balance and client id', () => {
    const create = jasmine.createSpy('create').and.returnValue(of({}));
    const component = setup({ create });
    component.form.setValue({ numero_cuenta: '478758', tipo_cuenta: 'Ahorro', saldo_inicial: '2000,5', identificacion_cliente: '1234', estado: true });
    component.submit();
    const sent = create.calls.mostRecent().args[0];
    expect(sent.saldo_inicial).toBe(2000.5);
    expect(sent.identificacion_cliente).toBe(1234);
    expect(sent.tipo_cuenta).toBe('Ahorro');
  });
});
