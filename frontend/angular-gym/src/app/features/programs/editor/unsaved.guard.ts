import { CanDeactivateFn } from '@angular/router';

/** A page that may hold edits the person has not saved. */
export interface HasUnsavedChanges {
  /** Resolves true when it is fine to leave (nothing to lose, saved, or discarded on purpose). */
  confirmLeave(): Promise<boolean>;
}

/** Stops a navigation away from a page with unsaved edits until the person decides what to do with them. */
export const unsavedGuard: CanDeactivateFn<HasUnsavedChanges> = (page) => page.confirmLeave();
