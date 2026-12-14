import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { AppError } from './app-error';
import { errorInterceptor } from './error.interceptor';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([errorInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  function failWith(status: number, body: object | string | null = null): Promise<AppError> {
    const result = new Promise<AppError>((resolve) => http.get('/x').subscribe({ error: resolve }));
    controller.expectOne('/x').flush(body, { status, statusText: 'err' });
    return result;
  }

  it('maps 0 to network (offline) with a plain message', async () => {
    const result = new Promise<AppError>((resolve) => http.get('/x').subscribe({ error: resolve }));
    controller.expectOne('/x').error(new ProgressEvent('error'), { status: 0 });
    const error = await result;
    expect(error.kind).toBe('network');
    expect(error.message).toBe('No connection. Check your network and try again.');
  });

  it('maps gateway failures 502/503/504 to unavailable', async () => {
    for (const status of [502, 503, 504]) expect((await failWith(status)).kind).toBe('unavailable');
  });

  it('maps 401, 403, 404 and 409 to their kinds', async () => {
    expect((await failWith(401)).kind).toBe('unauthorized');
    expect((await failWith(403)).kind).toBe('forbidden');
    expect((await failWith(404)).kind).toBe('not-found');
    expect((await failWith(409)).kind).toBe('conflict');
  });

  it('reads the problem body of a 422: detail, request id and field errors', async () => {
    const error = await failWith(422, {
      type: 'https://api.example-gym.app/problems/validation-error',
      title: 'Unprocessable',
      status: 422,
      detail: 'A field is not valid.',
      request_id: 'req_1',
      errors: [{ field: 'height_cm', code: 'min', message: 'must be at least 100' }],
    });
    expect(error.kind).toBe('validation');
    expect(error.message).toBe('A field is not valid.');
    expect(error.details.requestId).toBe('req_1');
    expect(error.details.fieldErrors).toEqual([
      { field: 'height_cm', code: 'min', message: 'must be at least 100' },
    ]);
  });

  it('shows a generic message with the request id on a 500, never internals', async () => {
    const error = await failWith(500, { status: 500, title: 'Internal server error', request_id: 'req_9' });
    expect(error.kind).toBe('server');
    expect(error.message).toBe('Something went wrong. Try again.');
    expect(error.details.requestId).toBe('req_9');
  });

  it('retries a 429 automatically after Retry-After and then succeeds', fakeAsync(() => {
    let result: unknown;
    http.get('/x').subscribe((value) => (result = value));

    controller.expectOne('/x').flush(null, { status: 429, statusText: 'Too Many', headers: { 'Retry-After': '2' } });
    tick(1999);
    controller.expectNone('/x');
    tick(1);
    controller.expectOne('/x').flush({ ok: true });

    expect(result).toEqual({ ok: true });
  }));

  it('gives up after repeated 429s with the rate limit message', fakeAsync(() => {
    let error: AppError | undefined;
    http.get('/x').subscribe({ error: (e) => (error = e) });

    for (let attempt = 0; attempt < 3; attempt++) {
      controller.expectOne('/x').flush(null, { status: 429, statusText: 'Too Many', headers: { 'Retry-After': '1' } });
      tick(1000);
    }

    expect(error?.kind).toBe('rate-limited');
    expect(error?.message).toBe('Too many requests, try again in a moment');
  }));
});
