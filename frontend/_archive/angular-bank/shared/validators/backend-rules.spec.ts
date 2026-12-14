import { FormControl } from '@angular/forms';
import { BackendRules, firstError } from './backend-rules';

const check = (rules: ReturnType<typeof BackendRules.name>, value: unknown) =>
  firstError(new FormControl(value, rules));

describe('BackendRules (data-model.md)', () => {
  it('Client.persona.nombre 2–16', () => {
    expect(check(BackendRules.name(), 'a')).not.toBeNull();
    expect(check(BackendRules.name(), 'ab')).toBeNull();
    expect(check(BackendRules.name(), 'a'.repeat(16))).toBeNull();
    expect(check(BackendRules.name(), 'a'.repeat(17))).not.toBeNull();
  });

  it('Client.persona.genero value set', () => {
    expect(check(BackendRules.gender(), 'Masculino')).toBeNull();
    expect(check(BackendRules.gender(), 'Femenino')).toBeNull();
    expect(check(BackendRules.gender(), 'Otro')).not.toBeNull();
  });

  it('Client.persona.edad integer', () => {
    expect(check(BackendRules.age(), '30')).toBeNull();
    expect(check(BackendRules.age(), 'abc')).not.toBeNull();
    expect(check(BackendRules.age(), '-1')).not.toBeNull();
    expect(check(BackendRules.age(), '2.5')).not.toBeNull();
  });

  it('Client.persona.identificacion / direccion / telefono / contraseña bounds', () => {
    expect(check(BackendRules.nationalId(), 'x'.repeat(15))).toBeNull();
    expect(check(BackendRules.nationalId(), 'x'.repeat(16))).not.toBeNull();
    expect(check(BackendRules.address(), 'x'.repeat(100))).toBeNull();
    expect(check(BackendRules.address(), 'x'.repeat(101))).not.toBeNull();
    expect(check(BackendRules.telephone(), 'x'.repeat(16))).toBeNull();
    expect(check(BackendRules.telephone(), 'x'.repeat(17))).not.toBeNull();
    expect(check(BackendRules.password(), 'xx')).toBeNull();
    expect(check(BackendRules.password(), 'x')).not.toBeNull();
  });

  it('Account rules', () => {
    expect(check(BackendRules.accountNumber(), 'x'.repeat(20))).toBeNull();
    expect(check(BackendRules.accountNumber(), 'x'.repeat(21))).not.toBeNull();
    expect(check(BackendRules.accountType(), 'Ahorro')).toBeNull();
    expect(check(BackendRules.accountType(), 'Plazo')).not.toBeNull();
    expect(check(BackendRules.initialBalance(), '0')).toBeNull();
    expect(check(BackendRules.initialBalance(), '10,5')).toBeNull();
    expect(check(BackendRules.initialBalance(), '-1')).not.toBeNull();
    expect(check(BackendRules.clientNationalId(), '1234')).toBeNull();
    expect(check(BackendRules.clientNationalId(), '12a')).not.toBeNull();
  });

  it('Movement rules', () => {
    expect(check(BackendRules.movementType(), 'Deposito')).toBeNull();
    expect(check(BackendRules.movementType(), 'Retiro')).not.toBeNull();
    expect(check(BackendRules.receiverAccount(), 'xx')).toBeNull();
    expect(check(BackendRules.receiverAccount(), 'x'.repeat(51))).not.toBeNull();
    expect(check(BackendRules.receiverAccountType(), 'Corriente')).toBeNull();
    expect(check(BackendRules.amount(), '0.01')).toBeNull();
    expect(check(BackendRules.amount(), '0')).not.toBeNull();
  });

  it('required fields report a message', () => {
    expect(check(BackendRules.name(), '')).toBe('Este campo es obligatorio.');
  });
});
