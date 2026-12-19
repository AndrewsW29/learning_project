import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ClientDetailPageComponent } from './client-detail-page.component';

const URL = apiUrl('/gyms/gym-a/clients/c1');
const CHRIS = {
  id: 'c1',
  date_of_birth: '1994-03-18',
  sex_for_formulas: 'male',
  height_cm: 178,
  training_experience: 'beginner',
  equipment_access: 'full_gym',
  activity_level: 'light',
  user: { full_name: 'Chris Client', email: 'c@example.com' },
};

describe('ClientDetailPageComponent', () => {
  let fixture: ComponentFixture<ClientDetailPageComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ClientDetailPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a', hasAnyRole: () => false } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: new Map([['id', 'c1']]) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClientDetailPageComponent);
    fixture.detectChanges();
  });

  it('shows loading, then the summary', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    controller.expectOne(URL).flush(CHRIS);
    fixture.detectChanges();

    expect(el().querySelector('h1')?.textContent).toContain('Chris Client');
    expect(el().querySelector('[data-testid="summary"]')?.textContent).toContain('178 cm');
  });

  it('shows the empty state for a client that is not found', () => {
    controller.expectOne(URL).flush({}, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(el().textContent).toContain('We could not find that client.');
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(URL).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    (el().querySelector('[data-testid="retry"]') as HTMLElement).click();
    controller.expectOne(URL).flush(CHRIS);
  });

  it('opens the edit form and shows the saved profile afterwards', () => {
    controller.expectOne(URL).flush(CHRIS);
    fixture.detectChanges();

    (el().querySelector('[data-testid="edit"]') as HTMLElement).click();
    fixture.detectChanges();
    expect(el().querySelector('form')).not.toBeNull();

    fixture.componentInstance.saved({ ...CHRIS, height_cm: 181 } as never);
    fixture.detectChanges();

    expect(el().querySelector('form')).toBeNull();
    expect(el().querySelector('[data-testid="summary"]')?.textContent).toContain('181 cm');
  });
});
