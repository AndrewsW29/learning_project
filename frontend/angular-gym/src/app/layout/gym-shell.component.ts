import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { Roles } from '../core/auth/roles';
import { NotificationBellComponent } from './notifications/notification-bell.component';

interface NavItem {
  path: string;
  label: string;
  /** Roles that may see this item; empty means everyone signed in. */
  roles: string[];
}

const ITEMS: NavItem[] = [
  { path: '/dashboard', label: 'Dashboard', roles: [] },
  { path: '/clients', label: 'Clients', roles: [] },
  { path: '/programs', label: 'Programs', roles: [] },
  { path: '/nutrition-plans', label: 'Nutrition plans', roles: [] },
  { path: '/exercises', label: 'Exercise library', roles: [] },
  { path: '/gym-settings', label: 'Gym settings', roles: [Roles.GymAdmin, Roles.PlatformAdmin] },
];

/** Coach workspace: sidebar (Dashboard … Gym settings), search on top, content on the right. */
@Component({
  selector: 'app-gym-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, NotificationBellComponent],
  template: `
    <div class="layout">
      <nav aria-label="Main" class="sidebar">
        @for (item of items(); track item.path) {
          <a [routerLink]="item.path" routerLinkActive="active">{{ item.label }}</a>
        }
      </nav>
      <div class="content">
        <header class="top">
          <input type="search" aria-label="Search" placeholder="Search clients, programs…" />
          <app-notification-bell />
          <a routerLink="/profile" class="profile-link">Profile</a>
          <button type="button" (click)="signOut()">Sign out</button>
        </header>
        <main><router-outlet /></main>
      </div>
    </div>
  `,
  styles: `
    .layout {
      display: flex;
      min-height: 100vh;
      background: var(--color-background);
    }
    .sidebar {
      width: 224px;
      padding: 16px 8px;
      background: var(--color-card);
      border-right: 1px solid var(--color-separator);
      display: flex;
      flex-direction: column;
      gap: 4px;
    }
    .sidebar a {
      display: flex;
      align-items: center;
      min-height: 44px;
      padding: 0 12px;
      border-radius: var(--radius-row);
      color: var(--color-label);
      text-decoration: none;
      font: var(--text-body);
    }
    .sidebar a.active {
      background: var(--chip-info-bg);
      color: var(--chip-info-fg);
      font-weight: 600;
    }
    .sidebar a:focus-visible,
    button:focus-visible,
    input:focus-visible {
      outline: 2px solid var(--color-accent);
      outline-offset: 2px;
    }
    .content {
      flex: 1;
      min-width: 0;
    }
    .top {
      display: flex;
      gap: 16px;
      padding: 12px 24px;
      align-items: center;
    }
    .top input {
      flex: 1;
      max-width: 480px;
      min-height: 44px;
      padding: 0 12px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      font: var(--text-body);
    }
    .top button {
      min-height: 44px;
      padding: 0 16px;
      border: 1px solid var(--color-separator);
      border-radius: var(--radius-row);
      background: var(--color-card);
      font: var(--text-subhead);
      cursor: pointer;
    }
    main {
      padding: 0 24px 24px;
      max-width: 1120px;
    }
    @media (max-width: 767px) {
      .layout {
        flex-direction: column-reverse;
      }
      .sidebar {
        width: auto;
        flex-direction: row;
        overflow-x: auto;
        border-right: 0;
        border-top: 1px solid var(--color-separator);
      }
    }
  `,
})
export class GymShellComponent {
  private readonly auth = inject(AuthService);

  items(): NavItem[] {
    return ITEMS.filter((item) => item.roles.length === 0 || this.auth.hasAnyRole(item.roles));
  }

  signOut(): void {
    this.auth.signOut();
  }
}
