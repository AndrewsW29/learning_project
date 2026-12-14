import { AbstractControl, ValidationErrors, ValidatorFn, Validators } from '@angular/forms';
import { ACCOUNT_TYPES, GENDERS, MOVEMENT_TYPES } from '../../core/models/models';

/**
 * Mirrors backend rules from specs/002-banking-ui-design/data-model.md.
 * Messages match the backend (Spanish).
 */
const size = (min: number, max: number, message: string): ValidatorFn[] => [
  Validators.required,
  (c: AbstractControl): ValidationErrors | null => {
    const length = String(c.value ?? '').length;
    return length >= min && length <= max ? null : { size: message };
  },
];

const oneOf = (values: readonly string[], message: string): ValidatorFn[] => [
  Validators.required,
  (c: AbstractControl) => (values.includes(c.value) ? null : { oneOf: message }),
];

const numeric = (message: string, accept: (n: number) => boolean): ValidatorFn[] => [
  Validators.required,
  (c: AbstractControl) => {
    const n = Number(String(c.value ?? '').replace(',', '.'));
    return String(c.value ?? '').trim() !== '' && Number.isFinite(n) && accept(n) ? null : { number: message };
  },
];

export const BackendRules = {
  // Client.persona.* / Client.contraseña
  name: () => size(2, 16, 'Por favor insertar un nombre correcto.'), // Client.persona.nombre
  gender: () => oneOf(GENDERS, 'Por favor insertar un genero correcto.'), // Client.persona.genero
  age: () => numeric('Por favor insertar una edad correcta.', (n) => Number.isInteger(n) && n >= 0), // Client.persona.edad
  nationalId: () => size(2, 15, 'Por favor insertar una identificación correcta.'), // Client.persona.identificacion
  address: () => size(2, 100, 'Por favor insertar una dirección correcta.'), // Client.persona.direccion
  telephone: () => size(2, 16, 'Por favor insertar un teléfono correcto.'), // Client.persona.telefono
  password: () => size(2, 16, 'Por favor insertar una contraseña correcta.'), // Client.contraseña
  // Account.*
  accountNumber: () => size(2, 20, 'Por favor insertar una cuenta correcto.'), // Account.numero_cuenta
  accountType: () => oneOf(ACCOUNT_TYPES, 'Por favor insertar una cuenta correcto.'), // Account.tipo_cuenta
  /** UI-only narrowing of Account.saldo_inicial: number >= 0. */
  initialBalance: () => numeric('Por favor insertar un saldo correcto.', (n) => n >= 0),
  clientNationalId: () => numeric('Por favor insertar una identificación correcta.', (n) => Number.isInteger(n)), // Account.identificacion_cliente (Long)
  // Movement.*
  movementType: () => oneOf(MOVEMENT_TYPES, 'Por favor insertar un movimiento correcto.'), // Movement.tipo_movimiento
  receiverAccount: () => size(2, 50, 'Por favor insertar una cuenta correcta a la que se envia.'), // Movement.cuenta_receptora
  receiverAccountType: () => oneOf(ACCOUNT_TYPES, 'Por favor insertar un tipo de cuenta correcta a la que se envia.'), // Movement.tipo_cuenta_receptora
  /** UI-only narrowing of Movement.valor: number > 0. */
  amount: () => numeric('Por favor insertar un valor correcto.', (n) => n > 0),
};

/** First error message of a control (Spanish), for display next to the field. */
export function firstError(control: AbstractControl | null): string | null {
  if (!control?.errors) return null;
  const e = control.errors;
  if (e['required']) return 'Este campo es obligatorio.';
  return (e['size'] ?? e['oneOf'] ?? e['number'] ?? 'Valor no válido.') as string;
}
