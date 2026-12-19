import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { AuthService } from '../../core/auth/auth.service';
import { ClientFormComponent } from './client-form.component';

const BASE = apiUrl('/gyms/gym-a/clients');
const EXISTING = {
  id: 'c1',
  date_of_birth: '1994-03-18',
  sex_for_formulas: 'male',
  gender_identity: 'man',
  height_cm: 178,
  training_experience: 'intermediate',
  equipment_access: 'home_basic',
  activity_level: 'moderate',
  notes: 'left shoulder',
  user: { full_name: 'Chris Client', email: 'c@example.com' },
};

describe('ClientFormComponent', () => {
  let fixture: ComponentFixture<ClientFormComponent>;
  let controller: HttpTestingController;
  const el = () => fixture.nativeElement as HTMLElement;
  const field = (name: string) =>
    el().querySelector(`[formcontrolname="${name}"]`) as HTMLInputElement;
  const setValue = (name: string, value: string) => {
    field(name).value = value;
    field(name).dispatchEvent(new Event('input'));
    field(name).dispatchEvent(new Event('change'));
  };
  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ClientFormComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { activeGymId: () => 'gym-a' } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClientFormComponent);
  });

  function fillNew() {
    fixture.detectChanges();
    setValue('full_name', 'Chris Client');
    setValue('email', 'chris@example.com');
    setValue('date_of_birth', '1994-03-18');
    setValue('height_cm', '178');
    fixture.detectChanges();
  }

  it('labels the sex field as used for calculations, apart from gender', () => {
    fixture.detectChanges();

    expect(el().textContent).toContain('Sex used for calculations');
    expect(el().textContent).toContain('Gender identity (optional)');
    expect(el().textContent).toContain('It is not their gender');
  });

  it('does not submit an invalid new client', () => {
    fixture.detectChanges();
    setValue('height_cm', '90');

    submit();

    controller.expectNone(BASE);
    expect(el().textContent).toContain('Height is between 100 and 250 cm.');
    expect(el().textContent).toContain('Enter their name.');
  });

  it('creates a client and emits it', () => {
    fillNew();
    let saved: unknown;
    fixture.componentInstance.saved.subscribe((client) => (saved = client));

    submit();

    const request = controller.expectOne(BASE);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(
      jasmine.objectContaining({
        full_name: 'Chris Client',
        email: 'chris@example.com',
        height_cm: 178,
        sex_for_formulas: 'male',
      }),
    );
    request.flush({ id: 'c1' });
    expect(saved).toEqual({ id: 'c1' });
  });

  it('keeps what was typed and explains a duplicate client', () => {
    fillNew();

    submit();
    controller.expectOne(BASE).flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain(
      'already a client',
    );
    expect(field('email').value).toBe('chris@example.com');
  });

  it('edits an existing client with a PATCH and does not offer name or email', () => {
    fixture.componentRef.setInput('client', EXISTING);
    fixture.detectChanges();
    expect(field('full_name')).toBeNull();
    expect(field('email')).toBeNull();
    expect(field('height_cm').value).toBe('178');
    setValue('height_cm', '181.5');

    submit();

    const request = controller.expectOne(`${BASE}/c1`);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body.height_cm).toBe(181.5);
    expect(request.request.body.email).toBeUndefined();
    request.flush({ ...EXISTING, height_cm: 181.5 });
  });

  it('can be cancelled', () => {
    fixture.detectChanges();
    let cancelled = false;
    fixture.componentInstance.cancelled.subscribe(() => (cancelled = true));

    (
      Array.from(el().querySelectorAll('button')).find((b) =>
        b.textContent?.includes('Cancel'),
      ) as HTMLElement
    ).click();

    expect(cancelled).toBeTrue();
  });
});
