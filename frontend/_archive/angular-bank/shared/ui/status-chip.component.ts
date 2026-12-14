import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { ES } from '../../core/i18n/es';

@Component({
  selector: 'app-status-chip',
  standalone: true,
  imports: [MatIconModule],
  template: `
    <span class="inline-flex items-center gap-1 px-2 rounded-full text-sm"
          [class.text-success]="active()" [class.text-text-muted]="!active()"
          [style.border]="'1px solid currentColor'">
      <mat-icon class="!w-4 !h-4 !text-base" aria-hidden="true">{{ active() ? 'check_circle' : 'remove_circle' }}</mat-icon>
      {{ active() ? labels.active : labels.inactive }}
    </span>
  `,
})
export class StatusChipComponent {
  readonly labels = ES.common;
  active = input.required<boolean>();
}
