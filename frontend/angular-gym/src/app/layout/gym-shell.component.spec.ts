import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { GymShellComponent } from './gym-shell.component';

describe('GymShellComponent', () => {
  function render(roles: string[]) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: AuthService,
          useValue: {
            hasAnyRole: (allowed: string[]) => allowed.some((r) => roles.includes(r)),
            signOut: () => undefined,
            activeGymId: () => null,
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(GymShellComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const labels = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('nav a')).map((a) => a.textContent?.trim());

  it('shows the coach workspace sections', () => {
    expect(labels(render(['trainer']))).toEqual([
      'Dashboard',
      'Clients',
      'Programs',
      'Nutrition plans',
      'Exercise library',
    ]);
  });

  it('shows Gym settings only to gym and platform admins', () => {
    expect(labels(render(['gym_admin']))).toContain('Gym settings');
    TestBed.resetTestingModule();
    expect(labels(render(['platform_admin']))).toContain('Gym settings');
    TestBed.resetTestingModule();
    expect(labels(render(['nutritionist']))).not.toContain('Gym settings');
  });

  it('has a notification bell in the top bar', () => {
    expect(render(['trainer']).querySelector('app-notification-bell [data-testid=bell]')).toBeTruthy();
  });

  it('has a labelled navigation, search and a main area', () => {
    const el = render(['trainer']);

    expect(el.querySelector('nav')?.getAttribute('aria-label')).toBe('Main');
    expect(el.querySelector('input[type=search]')?.getAttribute('aria-label')).toBe('Search');
    expect(el.querySelector('main')).toBeTruthy();
  });
});
