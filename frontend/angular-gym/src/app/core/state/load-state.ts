import { Signal, WritableSignal, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { AppError } from '../error/app-error';
import { toAppError } from '../error/error.interceptor';

/** The four screen states required by spec FR-003 / FR-005. */
export type LoadState<T> =
  | { status: 'loading' }
  | { status: 'empty' }
  | { status: 'error'; error: AppError }
  | { status: 'success'; data: T };

export interface ListLoader<T> {
  state: Signal<LoadState<T[]>>;
  load(): void;
}

/** Loads a list and exposes it as a LoadState signal (loading → empty | error | success). */
export function createListLoader<T>(source: () => Observable<T[]>): ListLoader<T> {
  const state: WritableSignal<LoadState<T[]>> = signal({ status: 'loading' });
  const load = () => {
    state.set({ status: 'loading' });
    source().subscribe({
      next: (items) => state.set(items.length === 0 ? { status: 'empty' } : { status: 'success', data: items }),
      error: (error: unknown) => state.set({ status: 'error', error: toAppError(error) }),
    });
  };
  return { state, load };
}
