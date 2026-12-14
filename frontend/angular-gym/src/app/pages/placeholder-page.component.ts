import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

/** Stand-in until the story that owns the page is built (see specs/001-gym-instructor-platform/tasks.md). */
@Component({
  selector: 'app-placeholder-page',
  standalone: true,
  template: `
    <nav aria-label="Breadcrumb" class="crumb">Home / {{ title }}</nav>
    <h1>{{ title }}</h1>
    <p>This page is built in a later story.</p>
  `,
  styles: `
    .crumb { font: var(--text-footnote); color: var(--color-secondary); }
    h1 { font: var(--text-large-title); color: var(--color-label); margin: 4px 0 8px; }
    p { color: var(--color-secondary); font: var(--text-body); }
  `,
})
export class PlaceholderPageComponent {
  readonly title = inject(ActivatedRoute).snapshot.data['title'] as string;
}
