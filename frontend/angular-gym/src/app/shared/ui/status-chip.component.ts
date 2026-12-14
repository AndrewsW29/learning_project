import { Component, computed, input } from '@angular/core';

export type ChipKind = 'on-track' | 'attention' | 'safety' | 'info';

const ICONS: Record<ChipKind, string> = { 'on-track': '✓', attention: '!', safety: '⚠', info: 'i' };

/** Status chip. The text always says the status; colour only reinforces it. */
@Component({
  selector: 'app-status-chip',
  standalone: true,
  template: `<span class="chip chip--{{ kind() }}"><span aria-hidden="true">{{ icon() }}</span>{{ label() }}</span>`,
  styles: `
    .chip { display: inline-flex; align-items: center; gap: 4px; padding: 2px 10px; border-radius: var(--radius-chip, 999px);
      font: var(--text-footnote); }
    .chip--on-track { color: var(--chip-on-track-fg); background: var(--chip-on-track-bg); }
    .chip--attention { color: var(--chip-attention-fg); background: var(--chip-attention-bg); }
    .chip--safety { color: var(--chip-safety-fg); background: var(--chip-safety-bg); }
    .chip--info { color: var(--chip-info-fg); background: var(--chip-info-bg); }
  `,
})
export class StatusChipComponent {
  kind = input.required<ChipKind>();
  label = input.required<string>();
  readonly icon = computed(() => ICONS[this.kind()]);
}
