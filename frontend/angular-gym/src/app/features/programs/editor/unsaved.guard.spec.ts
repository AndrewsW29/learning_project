import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { HasUnsavedChanges, unsavedGuard } from './unsaved.guard';

describe('unsavedGuard', () => {
  const run = (page: HasUnsavedChanges) =>
    TestBed.runInInjectionContext(() =>
      unsavedGuard(
        page,
        {} as ActivatedRouteSnapshot,
        {} as RouterStateSnapshot,
        {} as RouterStateSnapshot,
      ),
    );

  it('lets people leave when the page says so', async () => {
    expect(await run({ confirmLeave: () => Promise.resolve(true) })).toBeTrue();
  });

  it('keeps people on the page when it says no', async () => {
    expect(await run({ confirmLeave: () => Promise.resolve(false) })).toBeFalse();
  });
});
