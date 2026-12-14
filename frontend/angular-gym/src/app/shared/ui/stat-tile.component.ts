import { Component, input } from '@angular/core';

/** One number with its label, as on the coach dashboard tiles. */
@Component({
  selector: 'app-stat-tile',
  standalone: true,
  template: `
    <div class="tile">
      <div class="label">{{ label() }}</div>
      <div class="value tabular">{{ value() }}</div>
      @if (hint()) { <div class="hint">{{ hint() }}</div> }
    </div>
  `,
  styles: `
    .tile { background: var(--color-card); border-radius: var(--radius-card); padding: 16px; }
    .label { font: var(--text-subhead); color: var(--color-secondary); }
    .value { font: var(--text-title); color: var(--color-label); }
    .hint { font: var(--text-footnote); color: var(--color-secondary); }
    .tabular { font-variant-numeric: tabular-nums; }
  `,
})
export class StatTileComponent {
  label = input.required<string>();
  value = input.required<string>();
  hint = input<string>('');
}
