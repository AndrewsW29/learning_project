import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ClientsPageComponent } from './clients-page.component';

const BASE = apiUrl('/gyms/gym-a/clients');
const CHRIS = {
  id: 'c1',
  membership_status: 'active',
  user: { full_name: 'Chris Client', email: 'c@example.com' },
  assigned_staff: [{ full_name: 'Tom Trainer' }],
};

describe('ClientsPageComponent', () => {
  let fixture: ComponentFixture<ClientsPageComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const click = (id: string) =>
    (el().querySelector(`[data-testid="${id}"]`) as HTMLElement).click();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ClientsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClientsPageComponent);
    fixture.detectChanges();
  });

  function respondWith(clients: unknown[], url = `${BASE}?limit=100`) {
    controller.expectOne(url).flush({ data: clients });
    fixture.detectChanges();
  }

  it('shows loading, then clients with their staff', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respondWith([CHRIS]);

    expect(el().querySelectorAll('[data-testid="client-row"]').length).toBe(1);
    expect(el().textContent).toContain('Tom Trainer');
    expect(el().querySelector('a')?.getAttribute('href')).toBe('/clients/c1');
  });

  it('shows the empty state with an add action', () => {
    respondWith([]);

    expect(el().textContent).toContain('No clients yet.');
    click('empty-action');
    fixture.detectChanges();
    expect(el().querySelector('form')).not.toBeNull();
  });

  it('shows an inline error with Retry', () => {
    controller
      .expectOne(`${BASE}?limit=100`)
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    respondWith([]);
  });

  it('searches as you type', () => {
    respondWith([CHRIS]);
    const input = el().querySelector('[data-testid="search"]') as HTMLInputElement;
    input.value = 'chris';
    input.dispatchEvent(new Event('input'));

    respondWith([CHRIS], `${BASE}?limit=100&q=chris`);
    expect(el().querySelectorAll('[data-testid="client-row"]').length).toBe(1);
  });

  it('confirms a new client and reloads', () => {
    respondWith([]);
    click('new-client');
    fixture.detectChanges();

    const form = el().querySelector('app-client-form') as HTMLElement;
    expect(form).not.toBeNull();
    const page = fixture.componentInstance;
    page.created({ id: 'c2', user: { full_name: 'Dana Client' } } as never);
    respondWith([CHRIS]);

    expect(el().querySelector('[data-testid="notice"]')?.textContent).toContain(
      'Dana Client was added.',
    );
    expect(el().querySelector('form')).toBeNull();
  });
});
