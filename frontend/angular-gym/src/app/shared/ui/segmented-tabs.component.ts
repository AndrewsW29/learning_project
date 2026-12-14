import { Component, input, output } from '@angular/core';

export interface Tab {
  id: string;
  label: string;
}

/** Segmented control (Weight / Body fat / Strength). Works with mouse, touch and arrow keys. */
@Component({
  selector: 'app-segmented-tabs',
  standalone: true,
  template: `
    <div role="tablist" class="tabs">
      @for (tab of tabs(); track tab.id) {
        <button type="button" role="tab" [attr.aria-selected]="tab.id === selected()"
          [tabindex]="tab.id === selected() ? 0 : -1" [class.on]="tab.id === selected()"
          (click)="selectedChange.emit(tab.id)" (keydown)="onKey($event)">{{ tab.label }}</button>
      }
    </div>
  `,
  styles: `
    .tabs { display: inline-flex; background: var(--color-separator); border-radius: var(--radius-row); padding: 2px; }
    button { min-height: 44px; min-width: 44px; padding: 0 16px; border: 0; background: transparent; border-radius: 10px;
      font: var(--text-subhead); color: var(--color-label); cursor: pointer; }
    button.on { background: var(--color-card); font-weight: 600; }
    button:focus-visible { outline: 2px solid var(--color-accent); outline-offset: 2px; }
  `,
})
export class SegmentedTabsComponent {
  tabs = input.required<Tab[]>();
  selected = input.required<string>();
  selectedChange = output<string>();

  onKey(event: KeyboardEvent): void {
    const step = event.key === 'ArrowRight' ? 1 : event.key === 'ArrowLeft' ? -1 : 0;
    if (step === 0) return;
    const tabs = this.tabs();
    const current = tabs.findIndex((tab) => tab.id === this.selected());
    const next = tabs[(current + step + tabs.length) % tabs.length];
    this.selectedChange.emit(next.id);
    event.preventDefault();
  }
}
