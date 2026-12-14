import { Component, input, output } from '@angular/core';
import { LoadState } from '../../core/state/load-state';

/** Every screen shows loading, empty, error and success (constitution VIII). Content goes in on success. */
@Component({
  selector: 'app-view-state',
  standalone: true,
  template: `
    @switch (state().status) {
      @case ('loading') { <div role="status" class="box">Loading…</div> }
      @case ('empty') {
        <div class="box">
          <p>{{ emptyMessage() }}</p>
          @if (emptyActionLabel()) {
            <button type="button" data-testid="empty-action" (click)="emptyAction.emit()">{{ emptyActionLabel() }}</button>
          }
        </div>
      }
      @case ('error') {
        <div role="alert" class="box">
          <p>{{ errorMessage() }}</p>
          @if (requestId()) { <p class="small">Request id: {{ requestId() }}</p> }
          <button type="button" data-testid="retry" (click)="retry.emit()">Retry</button>
        </div>
      }
      @default { <ng-content /> }
    }
  `,
  styles: `
    .box { padding: 24px; text-align: center; color: var(--color-secondary); font: var(--text-body); }
    .small { font: var(--text-footnote); }
    button { min-height: 44px; min-width: 44px; padding: 0 16px; border: 0; border-radius: var(--radius-row);
      background: var(--color-accent); color: #fff; font: var(--text-headline); cursor: pointer; }
    button:focus-visible { outline: 2px solid var(--color-accent); outline-offset: 2px; }
  `,
})
export class ViewStateComponent {
  state = input.required<LoadState<unknown>>();
  emptyMessage = input('Nothing here yet.');
  emptyActionLabel = input<string>('');
  retry = output<void>();
  emptyAction = output<void>();

  errorMessage(): string {
    const state = this.state();
    return state.status === 'error' ? state.error.message : '';
  }

  requestId(): string | undefined {
    const state = this.state();
    return state.status === 'error' ? state.error.details.requestId : undefined;
  }
}
