import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ProgramsPageComponent } from './programs-page.component';

const BASE = apiUrl('/gyms/gym-a/programs');

describe('ProgramsPageComponent', () => {
  let fixture: ComponentFixture<ProgramsPageComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const click = (id: string) =>
    (el().querySelector(`[data-testid="${id}"]`) as HTMLElement).click();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProgramsPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ProgramsPageComponent);
    fixture.detectChanges();
  });

  function respond(rows: unknown[]) {
    controller.expectOne(`${BASE}?limit=100`).flush({ data: rows });
    fixture.detectChanges();
  }

  it('shows loading, then programs with a link to each', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    respond([
      { id: 'p1', name: 'Push Pull', is_template: true, status: 'draft' },
      { id: 'p2', name: 'For Chris', is_template: false, status: 'active' },
    ]);

    const rows = el().querySelectorAll('[data-testid="program"]');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Template');
    expect(rows[1].textContent).toContain('Client program');
    expect(rows[0].querySelector('a')?.getAttribute('href')).toBe('/programs/p1');
  });

  it('shows the empty state and an error with Retry', () => {
    respond([]);
    expect(el().textContent).toContain('No programs yet.');
  });

  it('shows an inline error with Retry', () => {
    controller
      .expectOne(`${BASE}?limit=100`)
      .flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    respond([]);
  });

  it('starts a template and opens it in the editor', () => {
    respond([]);
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    click('new');
    const request = controller.expectOne(BASE);
    expect(request.request.body).toEqual({ name: 'New template', is_template: true });
    request.flush({ id: 'p9' });

    expect(navigate).toHaveBeenCalledWith(['/programs', 'p9']);
  });

  it('says so when a template cannot be created', () => {
    respond([]);

    click('new');
    controller.expectOne(BASE).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
  });
});
