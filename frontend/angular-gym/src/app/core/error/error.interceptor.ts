import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, retry, throwError, timer } from 'rxjs';
import { AppError, AppErrorDetails, AppErrorKind, FieldError } from './app-error';

const MAX_RATE_LIMIT_RETRIES = 2;
const DEFAULT_RETRY_SECONDS = 1;

export const MESSAGES = {
  network: 'No connection. Check your network and try again.',
  unavailable: 'The service is not available right now. Try again in a moment.',
  unauthorized: 'Sign in again to continue.',
  forbidden: 'You are not allowed to do this.',
  notFound: 'We could not find that.',
  conflict: 'This already exists or has changed. Refresh and try again.',
  validation: 'Check the highlighted fields and try again.',
  rateLimited: 'Too many requests, try again in a moment',
  server: 'Something went wrong. Try again.',
  unknown: 'Unexpected error. Try again.',
} as const;

interface ProblemBody {
  detail?: string;
  request_id?: string;
  errors?: FieldError[];
}

/**
 * Turns failures into AppError (plain English, request id kept) and retries a 429 on its own,
 * waiting for the Retry-After seconds, before giving up with the rate limit message.
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) =>
  next(req).pipe(
    retry({
      count: MAX_RATE_LIMIT_RETRIES,
      delay: (error: unknown) =>
        isRateLimited(error) ? timer(retryAfterSeconds(error) * 1000) : throwError(() => error),
    }),
    catchError((error: unknown) => throwError(() => toAppError(error))),
  );

function isRateLimited(error: unknown): error is HttpErrorResponse {
  return error instanceof HttpErrorResponse && error.status === 429;
}

function retryAfterSeconds(error: HttpErrorResponse): number {
  const seconds = Number(error.headers.get('Retry-After'));
  return Number.isFinite(seconds) && seconds > 0 ? seconds : DEFAULT_RETRY_SECONDS;
}

export function toAppError(error: unknown): AppError {
  if (error instanceof AppError) return error;
  if (!(error instanceof HttpErrorResponse)) return new AppError('unknown', MESSAGES.unknown);

  const problem = (typeof error.error === 'object' && error.error !== null ? error.error : {}) as ProblemBody;
  const details: AppErrorDetails = { requestId: problem.request_id, fieldErrors: problem.errors };

  switch (error.status) {
    case 0:
      return new AppError('network', MESSAGES.network);
    case 401:
      return new AppError('unauthorized', MESSAGES.unauthorized, details);
    case 403:
      return new AppError('forbidden', MESSAGES.forbidden, details);
    case 404:
      return new AppError('not-found', MESSAGES.notFound, details);
    case 409:
      return new AppError('conflict', problem.detail ?? MESSAGES.conflict, details);
    case 429:
      return new AppError('rate-limited', MESSAGES.rateLimited, details);
    case 502:
    case 503:
    case 504:
      return new AppError('unavailable', MESSAGES.unavailable, details);
    default:
      return fromStatus(error.status, problem, details);
  }
}

function fromStatus(status: number, problem: ProblemBody, details: AppErrorDetails): AppError {
  const kind: AppErrorKind = status >= 500 ? 'server' : status >= 400 ? 'validation' : 'unknown';
  if (kind === 'server') return new AppError('server', MESSAGES.server, details);
  if (kind === 'validation') return new AppError('validation', problem.detail ?? MESSAGES.validation, details);
  return new AppError('unknown', MESSAGES.unknown, details);
}
