import { Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { AppError } from '../../core/error/app-error';
import { ES } from '../../core/i18n/es';

/** Error state with Retry: offline, gateway fallback (service unavailable), validation or unknown errors. */
@Component({
  selector: 'app-service-unavailable',
  standalone: true,
  imports: [MatButtonModule, MatIconModule],
  template: `
    <section class="flex flex-col items-center text-center gap-2 py-8" role="alert" data-testid="error-state">
      <mat-icon aria-hidden="true">{{ content().icon }}</mat-icon>
      <h2 class="text-lg font-medium m-0">{{ content().title }}</h2>
      <p class="text-text-muted m-0">{{ content().message }}</p>
      <button mat-flat-button type="button" (click)="retry.emit()">{{ labels.retry }}</button>
    </section>
  `,
})
export class ServiceUnavailableComponent {
  readonly labels = ES.common;
  error = input.required<AppError>();
  retry = output<void>();

  content = computed(() => {
    const error = this.error();
    switch (error.kind) {
      case 'network': return { icon: 'wifi_off', title: ES.state.offlineTitle, message: ES.state.offlineMessage };
      case 'unavailable': return { icon: 'cloud_off', title: ES.state.unavailableTitle, message: ES.state.unavailableMessage };
      default: return { icon: 'error_outline', title: ES.state.errorTitle, message: error.message };
    }
  });
}
