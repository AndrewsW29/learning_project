/** Typed API models. Field names follow the backend JSON; constraints: specs/002-banking-ui-design/data-model.md */

export const GENDERS = ['Masculino', 'Femenino'] as const; // Client.persona.genero
export const ACCOUNT_TYPES = ['Ahorro', 'Corriente'] as const; // Account.tipo_cuenta, Movement.tipo_cuenta_receptora
export const MOVEMENT_TYPES = ['Transferencia', 'Deposito'] as const; // Movement.tipo_movimiento

export type Gender = (typeof GENDERS)[number];
export type AccountType = (typeof ACCOUNT_TYPES)[number];
export type MovementType = (typeof MOVEMENT_TYPES)[number];

/** Backend serializes `estado` as the string "true" / "false". */
export type BackendBool = 'true' | 'false' | boolean;

export interface Person {
  id?: number;
  nombre: string;
  genero: Gender | string;
  edad: number;
  identificacion: string;
  direccion: string;
  telefono: string;
}

export interface Client {
  id?: number;
  persona: Person;
  contraseña?: string;
  estado?: BackendBool;
}

export interface Account {
  id?: number;
  identificacion_cliente?: number;
  cliente?: Client;
  numero_cuenta: string;
  tipo_cuenta: AccountType | string;
  saldo_inicial?: number;
  estado?: BackendBool;
}

export interface Movement {
  id?: number;
  cuenta?: Account;
  tipo_movimiento: MovementType | string;
  cuenta_receptora: string;
  tipo_cuenta_receptora: AccountType | string;
  valor?: number;
  /** `yyyy-MM-dd HH:mm:ss` */
  fecha_transferencia?: string;
}

/** Response of DELETE endpoints. */
export interface WriteResponse {
  id?: number;
  mensaje: string;
}

/** Converts the backend "true"/"false" string (or boolean) to a boolean. */
export function toBool(value: BackendBool | undefined): boolean {
  return value === true || value === 'true';
}

/** `yyyy-MM-dd HH:mm:ss` as expected by the backend (Movement.fecha_transferencia). */
export function formatBackendDate(date: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${p(date.getMonth() + 1)}-${p(date.getDate())} ${p(date.getHours())}:${p(date.getMinutes())}:${p(date.getSeconds())}`;
}

/** `yyyy-MM-dd` for the report query parameters. */
export function formatDay(date: Date): string {
  return formatBackendDate(date).slice(0, 10);
}
