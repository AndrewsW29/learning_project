import { Component, input, output } from '@angular/core';
import { LoadState } from '../../core/state/load-state';
import { EmptyStateComponent } from './empty-state.component';
import { ServiceUnavailableComponent } from './service-unavailable.component';
import { SkeletonComponent } from './skeleton.component';

/** Renders the four states of a LoadState; projects its content on success. */
@Component({
  selector: 'app-state-host',
  standalone: true,
  imports: [EmptyStateComponent, ServiceUnavailableComponent, SkeletonComponent],
  template: `
    @switch (state().status) {
      @case ('loading') { <app-skeleton /> }
      @case ('empty') { <app-empty-state [actionLabel]="emptyActionLabel()" (action)="emptyAction.emit()" /> }
      @case ('error') {
        @if (errorOf(); as error) { <app-service-unavailable [error]="error" (retry)="retry.emit()" /> }
      }
      @default { <ng-content /> }
    }
  `,
})
export class StateHostComponent {
  state = input.required<LoadState<unknown>>();
  emptyActionLabel = input<string | null>(null);
  retry = output<void>();
  emptyAction = output<void>();

  errorOf() {
    const state = this.state();
    return state.status === 'error' ? state.error : null;
  }
}
