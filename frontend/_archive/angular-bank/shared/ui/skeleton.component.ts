import { Component, input } from '@angular/core';
import { ES } from '../../core/i18n/es';

@Component({
  selector: 'app-skeleton',
  standalone: true,
  template: `
    <div role="status" [attr.aria-label]="label" data-testid="skeleton">
      @for (row of rows(); track row) {
        <div class="skeleton-row h-11 rounded-control bg-surface-alt mb-2"></div>
      }
    </div>
  `,
  styles: [`
    .skeleton-row { animation: pulse 1.2s ease-in-out infinite; }
    @keyframes pulse { 50% { opacity: 0.5; } }
  `],
})
export class SkeletonComponent {
  readonly label = ES.common.loading;
  count = input(6);
  rows() { return Array.from({ length: this.count() }, (_, i) => i); }
}
