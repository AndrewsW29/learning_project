import { ACCOUNT_TYPES, GENDERS, MOVEMENT_TYPES, formatBackendDate, formatDay, toBool } from './models';

describe('models', () => {
  it('exposes the backend value sets', () => {
    expect([...GENDERS]).toEqual(['Masculino', 'Femenino']); // Client.persona.genero
    expect([...ACCOUNT_TYPES]).toEqual(['Ahorro', 'Corriente']); // Account.tipo_cuenta
    expect([...MOVEMENT_TYPES]).toEqual(['Transferencia', 'Deposito']); // Movement.tipo_movimiento
  });

  it('converts the backend "true"/"false" strings (Client.estado, Account.estado)', () => {
    expect(toBool('true')).toBeTrue();
    expect(toBool('false')).toBeFalse();
    expect(toBool(true)).toBeTrue();
    expect(toBool(undefined)).toBeFalse();
  });

  it('formats Movement.fecha_transferencia as yyyy-MM-dd HH:mm:ss', () => {
    expect(formatBackendDate(new Date(2026, 0, 5, 9, 3, 7))).toBe('2026-01-05 09:03:07');
    expect(formatDay(new Date(2026, 0, 5, 9, 3, 7))).toBe('2026-01-05');
  });
});
