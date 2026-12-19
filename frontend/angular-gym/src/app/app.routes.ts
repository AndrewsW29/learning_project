import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';
import { Roles, STAFF_ROLES } from './core/auth/roles';
import { GymShellComponent } from './layout/gym-shell.component';
import { ForbiddenPageComponent } from './pages/forbidden-page.component';
import { GymsPageComponent } from './features/gyms/gyms-page.component';
import { ProfilePageComponent } from './features/profile/profile-page.component';
import { MembersPageComponent } from './features/gym-settings/members/members-page.component';
import { ClientDetailPageComponent } from './features/clients/client-detail-page.component';
import { ClientsPageComponent } from './features/clients/clients-page.component';
import { ExercisesPageComponent } from './features/exercises/exercises-page.component';
import { ProgramEditorComponent } from './features/programs/editor/program-editor.component';
import { unsavedGuard } from './features/programs/editor/unsaved.guard';
import { ProgramsPageComponent } from './features/programs/programs-page.component';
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
      { path: 'clients', component: ClientsPageComponent },
      { path: 'clients/:id', component: ClientDetailPageComponent },
      { path: 'programs', component: ProgramsPageComponent },
      { path: 'programs/:id', component: ProgramEditorComponent, canDeactivate: [unsavedGuard] },
      {
        path: 'nutrition-plans',
        component: PlaceholderPageComponent,
        data: { title: 'Nutrition plans' },
      },
      { path: 'exercises', component: ExercisesPageComponent },
      {
        path: 'gym-settings',
        component: MembersPageComponent,
        canActivate: [roleGuard(Roles.GymAdmin, Roles.PlatformAdmin)],
      },
      { path: 'profile', component: ProfilePageComponent },
      { path: 'gyms', component: GymsPageComponent, canActivate: [roleGuard(Roles.PlatformAdmin)] },
      { path: 'forbidden', component: ForbiddenPageComponent },
    ],
  },
];
