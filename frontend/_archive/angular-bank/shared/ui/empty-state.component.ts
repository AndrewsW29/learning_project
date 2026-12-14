import { Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { ES } from '../../core/i18n/es';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  imports: [MatButtonModule, MatIconModule],
  template: `
    <section class="flex flex-col items-center text-center gap-2 py-8" data-testid="empty-state">
      <mat-icon aria-hidden="true">inbox</mat-icon>
      <h2 class="text-lg font-medium m-0">{{ title() }}</h2>
      @if (actionLabel()) {
        <button mat-flat-button type="button" (click)="action.emit()">{{ actionLabel() }}</button>
      }
    </section>
  `,
})
export class EmptyStateComponent {
  title = input<string>(ES.state.emptyTitle);
  actionLabel = input<string | null>(null);
  action = output<void>();
}
