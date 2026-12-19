import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { ProfilePageComponent } from './profile-page.component';

const ME = {
  user: {
    id: 'u1',
    email: 'c@example.com',
    full_name: 'Chris Client',
    preferred_name: 'Chris',
    phone: '+1 555 0142',
    locale: 'en',
    display_units: 'metric',
  },
  is_platform_admin: false,
  memberships: [{ role: 'client' }, { role: 'gym_admin' }],
};

describe('ProfilePageComponent', () => {
  let fixture: ComponentFixture<ProfilePageComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const input = (name: string) =>
    el().querySelector(`[formcontrolname="${name}"]`) as HTMLInputElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProfilePageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ProfilePageComponent);
    fixture.detectChanges();
  });

  function loaded() {
    controller.expectOne(apiUrl('/me')).flush(ME);
    fixture.detectChanges();
  }

  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  it('shows loading, then the person and their roles', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    loaded();

    expect(input('full_name').value).toBe('Chris Client');
    expect(input('phone').value).toBe('+1 555 0142');
    expect(el().querySelector('[data-testid="roles"]')?.textContent).toContain(
      'client · gym admin',
    );
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(apiUrl('/me')).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    (el().querySelector('[data-testid="retry"]') as HTMLElement).click();
    controller.expectOne(apiUrl('/me')).flush(ME);
  });

  it('saves a switch to imperial', () => {
    loaded();
    (el().querySelectorAll('.tabs button')[1] as HTMLElement).click();
    fixture.detectChanges();

    submit();

    const request = controller.expectOne(apiUrl('/me'));
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body.display_units).toBe('imperial');
    request.flush({});
    fixture.detectChanges();
    expect(el().querySelector('[data-testid="saved"]')).not.toBeNull();
  });

  it('sends null to clear the phone', () => {
    loaded();
    input('phone').value = '';
    input('phone').dispatchEvent(new Event('input'));

    submit();

    const request = controller.expectOne(apiUrl('/me'));
    expect(request.request.body.phone).toBeNull();
    request.flush({});
  });

  it('does not save a blank name', () => {
    loaded();
    input('full_name').value = '  ';
    input('full_name').dispatchEvent(new Event('input'));

    submit();

    controller.expectNone(apiUrl('/me'));
    expect(el().textContent).toContain('Enter your name.');
  });

  it('keeps what was typed when saving fails', () => {
    loaded();
    submit();
    controller.expectOne(apiUrl('/me')).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')).not.toBeNull();
    expect(input('full_name').value).toBe('Chris Client');
  });
});
