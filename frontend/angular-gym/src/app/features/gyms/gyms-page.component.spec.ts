import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { GymsPageComponent } from './gyms-page.component';

describe('GymsPageComponent', () => {
  let fixture: ComponentFixture<GymsPageComponent>;
  let controller: HttpTestingController;
  const listUrl = apiUrl('/gyms?limit=100');

  const el = () => fixture.nativeElement as HTMLElement;
  const click = (testId: string) =>
    (el().querySelector(`[data-testid="${testId}"]`) as HTMLElement).click();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GymsPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GymsPageComponent);
    fixture.detectChanges();
  });

  function respondWith(gyms: unknown[]) {
    controller.expectOne(listUrl).flush({ data: gyms, pagination: {} });
    fixture.detectChanges();
  }

  function fill(name: string, slug: string, email: string) {
    click('new-gym');
    fixture.detectChanges();
    const set = (control: string, value: string) => {
      const input = el().querySelector(`[formcontrolname="${control}"]`) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    set('name', name);
    set('slug', slug);
    set('first_admin_email', email);
    fixture.detectChanges();
  }

  const submit = () => {
    (el().querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };

  it('shows loading first', () => {
    expect(el().querySelector('[role="status"]')?.textContent).toContain('Loading');
    controller.expectOne(listUrl).flush({ data: [] });
  });

  it('lists gyms on success', () => {
    respondWith([
      {
        id: 'g1',
        name: 'Iron Works',
        slug: 'iron-works',
        timezone: 'UTC',
        created_at: '2026-09-01T16:05:00Z',
      },
    ]);

    expect(el().querySelectorAll('[data-testid="gym-row"]').length).toBe(1);
    expect(el().textContent).toContain('iron-works');
  });

  it('shows the empty state with a way to add one', () => {
    respondWith([]);

    expect(el().textContent).toContain('No gyms yet.');
    click('empty-action');
    fixture.detectChanges();
    expect(el().querySelector('form')).not.toBeNull();
  });

  it('shows an inline error with Retry', () => {
    controller.expectOne(listUrl).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(el().querySelector('[role="alert"]')).not.toBeNull();
    click('retry');
    controller.expectOne(listUrl).flush({ data: [] });
  });

  it('does not submit an invalid form', () => {
    respondWith([]);
    fill('Iron Works', 'Not A Slug', 'not-an-email');

    submit();

    controller.expectNone(apiUrl('/gyms'));
    expect(el().textContent).toContain('lowercase letters');
    expect(el().textContent).toContain('valid email');
  });

  it('creates a gym, confirms, and reloads the list', () => {
    respondWith([]);
    fill('Iron Works', 'iron-works', 'ana@example.com');

    submit();

    const request = controller.expectOne(apiUrl('/gyms'));
    expect(request.request.body).toEqual({
      name: 'Iron Works',
      slug: 'iron-works',
      first_admin_email: 'ana@example.com',
    });
    request.flush({ id: 'g1', name: 'Iron Works' });
    controller
      .expectOne(listUrl)
      .flush({ data: [{ id: 'g1', name: 'Iron Works', slug: 'iron-works' }] });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="created"]')?.textContent).toContain('Iron Works');
    expect(el().querySelector('form')).toBeNull();
  });

  it('keeps what was typed and explains a taken slug', () => {
    respondWith([]);
    fill('Iron Works', 'iron-works', 'ana@example.com');

    submit();
    controller
      .expectOne(apiUrl('/gyms'))
      .flush({ detail: 'taken' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(el().querySelector('[data-testid="problem"]')?.textContent).toContain('already taken');
    expect((el().querySelector('[formcontrolname="name"]') as HTMLInputElement).value).toBe(
      'Iron Works',
    );
  });
});
