export type AppErrorKind =
  | 'network'
  | 'unavailable'
  | 'unauthorized'
  | 'forbidden'
  | 'not-found'
  | 'conflict'
  | 'validation'
  | 'rate-limited'
  | 'server'
  | 'unknown';

export interface FieldError {
  field: string;
  code?: string;
  message: string;
}

export interface AppErrorDetails {
  /** Quote this when contacting support (from the problem body). */
  requestId?: string;
  fieldErrors?: FieldError[];
}

export class AppError extends Error {
  constructor(
    public readonly kind: AppErrorKind,
    message: string,
    public readonly details: AppErrorDetails = {},
  ) {
    super(message);
    this.name = 'AppError';
  }
}
