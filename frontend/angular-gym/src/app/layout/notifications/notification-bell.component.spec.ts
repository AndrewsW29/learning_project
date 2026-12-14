import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AppError } from '../../core/error/app-error';
import { AppNotification, NotificationService } from '../../core/notifications/notification.service';
import { NotificationBellComponent } from './notification-bell.component';

const n = (id: string, read: boolean): AppNotification => ({
  id,
  kind: 'injury_recorded',
  title: `Title ${id}`,
  body: `Body ${id}`,
  created_at: '2026-12-13T10:00:00Z',
  read_at: read ? '2026-12-13T11:00:00Z' : null,
});

describe('NotificationBellComponent', () => {
  function create(service: Partial<NotificationService>) {
    TestBed.configureTestingModule({ providers: [{ provide: NotificationService, useValue: service }] });
    const fixture = TestBed.createComponent(NotificationBellComponent);
    fixture.detectChanges();
    return fixture;
  }

  const el = (f: { nativeElement: HTMLElement }) => f.nativeElement;
  const button = (f: { nativeElement: HTMLElement }) => el(f).querySelector('[data-testid=bell]') as HTMLButtonElement;

  it('shows the unread count in the accessible name', () => {
    const fixture = create({ list: () => of({ data: [n('1', false), n('2', true), n('3', false)] }) });

    expect(button(fixture).getAttribute('aria-label')).toBe('Notifications, 2 unread');
    expect(el(fixture).querySelector('[data-testid=badge]')?.textContent?.trim()).toBe('2');
  });

  it('hides the badge when everything is read', () => {
    const fixture = create({ list: () => of({ data: [n('1', true)] }) });

    expect(el(fixture).querySelector('[data-testid=badge]')).toBeNull();
    expect(button(fixture).getAttribute('aria-label')).toBe('Notifications, none unread');
  });

  it('opens the list and shows each notification', () => {
    const fixture = create({ list: () => of({ data: [n('1', false)] }) });

    button(fixture).click();
    fixture.detectChanges();

    expect(button(fixture).getAttribute('aria-expanded')).toBe('true');
    expect(el(fixture).textContent).toContain('Title 1');
    expect(el(fixture).textContent).toContain('Body 1');
  });

  it('marks a notification read when it is chosen', () => {
    const markRead = jasmine.createSpy('markRead').and.returnValue(of(n('1', true)));
    const fixture = create({ list: () => of({ data: [n('1', false)] }), markRead });
    button(fixture).click();
    fixture.detectChanges();

    (el(fixture).querySelector('[data-testid=item]') as HTMLElement).click();
    fixture.detectChanges();

    expect(markRead).toHaveBeenCalledWith('1');
    expect(button(fixture).getAttribute('aria-label')).toBe('Notifications, none unread');
  });

  it('marks all as read', () => {
    const markRead = jasmine.createSpy('markRead').and.callFake((id: string) => of(n(id, true)));
    const fixture = create({ list: () => of({ data: [n('1', false), n('2', false)] }), markRead });
    button(fixture).click();
    fixture.detectChanges();

    (el(fixture).querySelector('[data-testid=mark-all]') as HTMLElement).click();

    expect(markRead).toHaveBeenCalledTimes(2);
  });

  it('shows an empty message when there is nothing', () => {
    const fixture = create({ list: () => of({ data: [] }) });
    button(fixture).click();
    fixture.detectChanges();

    expect(el(fixture).textContent).toContain('You are all caught up.');
  });

  it('shows an error with Retry that loads again', () => {
    let calls = 0;
    const fixture = create({
      list: () => (++calls === 1 ? throwError(() => new AppError('server', 'Something went wrong. Try again.')) : of({ data: [] })),
    });
    button(fixture).click();
    fixture.detectChanges();
    expect(el(fixture).textContent).toContain('Something went wrong. Try again.');

    (el(fixture).querySelector('[data-testid=retry]') as HTMLElement).click();
    fixture.detectChanges();

    expect(calls).toBe(2);
  });

  it('closes with Escape', () => {
    const fixture = create({ list: () => of({ data: [] }) });
    button(fixture).click();
    fixture.detectChanges();

    el(fixture).dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();

    expect(button(fixture).getAttribute('aria-expanded')).toBe('false');
  });
});
