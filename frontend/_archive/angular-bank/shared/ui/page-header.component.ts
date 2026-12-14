import { Component, input } from '@angular/core';

@Component({
  selector: 'app-page-header',
  standalone: true,
  template: `
    <header class="flex flex-wrap items-center justify-between gap-2 mb-4">
      <h1 class="text-2xl font-medium m-0">{{ title() }}</h1>
      <div class="flex items-center gap-2"><ng-content /></div>
    </header>
  `,
})
export class PageHeaderComponent {
  title = input.required<string>();
}
