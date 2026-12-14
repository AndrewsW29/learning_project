import { Component, HostListener, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { ES } from '../core/i18n/es';

interface NavItem { path: string; label: string; icon: string; }

/** Sidebar from 768 px, bottom navigation below (design-system.md §5). */
@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatIconModule],
  template: `
    @if (offline()) {
      <div role="status" class="bg-warning text-surface text-center p-2" data-testid="offline-banner">{{ labels.offlineTitle }}</div>
    }
    <div class="flex min-h-screen">
      <nav aria-label="Principal" [class]="navClass()">
        @for (item of items; track item.path) {
          <a [routerLink]="item.path" routerLinkActive="text-accent font-medium"
             class="flex items-center gap-2 min-h-[44px] px-4 no-underline text-text">
            <mat-icon aria-hidden="true">{{ item.icon }}</mat-icon>
            <span>{{ item.label }}</span>
          </a>
        }
      </nav>
      <main class="flex-1 p-4 md:p-6 xl:p-8 max-w-content w-full mx-auto pb-20 md:pb-6">
        <router-outlet />
      </main>
    </div>
  `,
})
export class ShellComponent {
  readonly labels = ES.state;
  readonly items: NavItem[] = [
    { path: '/inicio', label: ES.nav.home, icon: 'home' },
    { path: '/clientes', label: ES.nav.clients, icon: 'people' },
    { path: '/cuentas', label: ES.nav.accounts, icon: 'account_balance' },
    { path: '/movimientos', label: ES.nav.movements, icon: 'swap_horiz' },
    { path: '/reporte', label: ES.nav.report, icon: 'summarize' },
  ];
  offline = signal(typeof navigator !== 'undefined' ? !navigator.onLine : false);

  @HostListener('window:offline') onOffline() { this.offline.set(true); }
  @HostListener('window:online') onOnline() { this.offline.set(false); }

  navClass() {
    return 'bg-surface-alt border-border fixed bottom-0 inset-x-0 flex justify-around border-t md:static md:flex-col md:justify-start md:w-56 md:border-t-0 md:border-r md:pt-4';
  }
}
