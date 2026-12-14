import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AuthService } from '../auth/auth.service';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  let controller: HttpTestingController;
  let auth: { activeGymId: () => string | null };

  beforeEach(() => {
    auth = { activeGymId: () => 'gym-a' };
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: AuthService, useValue: auth }],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  const base = `${environment.apiBaseUrl}/gyms/gym-a/notifications`;

  it('lists the notifications of the active gym', () => {
    let result: unknown;
    TestBed.inject(NotificationService).list().subscribe((page) => (result = page));

    const request = controller.expectOne(`${base}?limit=25`);
    request.flush({ data: [{ id: 'n1', title: 'New injury recorded' }], pagination: { next_cursor: null, has_more: false } });

    expect((result as { data: unknown[] }).data.length).toBe(1);
  });

  it('marks one as read', () => {
    TestBed.inject(NotificationService).markRead('n1').subscribe();

    const request = controller.expectOne(`${base}/n1/read`);
    expect(request.request.method).toBe('POST');
    request.flush({ id: 'n1', read_at: '2026-12-13T10:00:00Z' });
  });

  it('does nothing when no gym is active', () => {
    auth.activeGymId = () => null;
    let called = false;

    TestBed.inject(NotificationService).list().subscribe({ complete: () => (called = true) });

    controller.expectNone(base);
    expect(called).toBeTrue();
  });
});
