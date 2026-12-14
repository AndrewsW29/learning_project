import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { ES } from '../../core/i18n/es';
import { PageHeaderComponent } from '../../shared/ui/page-header.component';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [RouterLink, MatIconModule, PageHeaderComponent],
  template: `
    <app-page-header [title]="t.title" />
    <p class="text-text-muted mt-0">{{ t.subtitle }}</p>
    <div class="grid gap-4 grid-cols-1 sm:grid-cols-2 xl:grid-cols-4">
      @for (card of cards; track card.path) {
        <a [routerLink]="card.path" class="flex flex-col items-center gap-2 p-6 border border-border rounded-card no-underline text-text min-h-[110px]" [attr.data-testid]="'home-' + card.path">
          <mat-icon aria-hidden="true">{{ card.icon }}</mat-icon>
          <span class="text-lg font-medium">{{ card.label }}</span>
        </a>
      }
    </div>
  `,
})
export class HomeComponent {
  readonly t = ES.home;
  readonly cards = [
    { path: '/clientes', label: ES.nav.clients, icon: 'people' },
    { path: '/cuentas', label: ES.nav.accounts, icon: 'account_balance' },
    { path: '/movimientos', label: ES.nav.movements, icon: 'swap_horiz' },
    { path: '/reporte', label: ES.nav.report, icon: 'summarize' },
  ];
}
