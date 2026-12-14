import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden-page',
  standalone: true,
  imports: [RouterLink],
  template: `
    <h1>You do not have access</h1>
    <p>Your role cannot open this page. Ask a gym admin if you need it.</p>
    <a routerLink="/dashboard">Back to the dashboard</a>
  `,
  styles: `
    h1 { font: var(--text-title); color: var(--color-label); }
    p { font: var(--text-body); color: var(--color-secondary); }
    a { display: inline-flex; align-items: center; min-height: 44px; color: var(--color-accent); }
  `,
})
export class ForbiddenPageComponent {}
