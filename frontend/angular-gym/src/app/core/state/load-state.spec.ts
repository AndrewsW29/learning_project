import { of, throwError } from 'rxjs';
import { AppError } from '../error/app-error';
import { createListLoader } from './load-state';

describe('createListLoader', () => {
  it('starts loading, then succeeds', () => {
    const loader = createListLoader(() => of([1, 2]));
    expect(loader.state().status).toBe('loading');
    loader.load();
    expect(loader.state()).toEqual({ status: 'success', data: [1, 2] });
  });

  it('maps an empty list to empty', () => {
    const loader = createListLoader(() => of([]));
    loader.load();
    expect(loader.state().status).toBe('empty');
  });

  it('maps failures to AppError and recovers on retry', () => {
    let fail = true;
    const loader = createListLoader(() => (fail ? throwError(() => new AppError('unavailable', 'x')) : of([7])));
    loader.load();
    const state = loader.state();
    expect(state.status).toBe('error');
    if (state.status === 'error') expect(state.error.kind).toBe('unavailable');
    fail = false;
    loader.load();
    expect(loader.state()).toEqual({ status: 'success', data: [7] });
  });
});
