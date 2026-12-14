import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';
import { Roles, STAFF_ROLES } from './core/auth/roles';
import { GymShellComponent } from './layout/gym-shell.component';
import { ForbiddenPageComponent } from './pages/forbidden-page.component';
import { PlaceholderPageComponent } from './pages/placeholder-page.component';

/** Coach workspace routes. Each placeholder is replaced by the page of its story. */
export const routes: Routes = [
  {
    path: '',
    component: GymShellComponent,
    canActivate: [roleGuard(...STAFF_ROLES)],
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', component: PlaceholderPageComponent, data: { title: 'Dashboard' } },
      { path: 'clients', component: PlaceholderPageComponent, data: { title: 'Clients' } },
      { path: 'programs', component: PlaceholderPageComponent, data: { title: 'Programs' } },
      { path: 'nutrition-plans', component: PlaceholderPageComponent, data: { title: 'Nutrition plans' } },
      { path: 'exercises', component: PlaceholderPageComponent, data: { title: 'Exercise library' } },
      {
        path: 'gym-settings',
        component: PlaceholderPageComponent,
        data: { title: 'Gym settings' },
        canActivate: [roleGuard(Roles.GymAdmin, Roles.PlatformAdmin)],
      },
      { path: 'forbidden', component: ForbiddenPageComponent },
    ],
  },
];
