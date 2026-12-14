import { Component, computed, HostListener, inject, OnInit, signal } from '@angular/core';
import { AppNotification, NotificationService } from '../../core/notifications/notification.service';
import { toAppError } from '../../core/error/error.interceptor';
import { LoadState } from '../../core/state/load-state';
import { StatusChipComponent } from '../../shared/ui/status-chip.component';
import { ViewStateComponent } from '../../shared/ui/view-state.component';

/** Bell with an unread count and a list of the person's notifications (in the top bar of the coach workspace). */
@Component({
  selector: 'app-notification-bell',
  standalone: true,
  imports: [ViewStateComponent, StatusChipComponent],
  template: `
    <button type="button" class="bell" data-testid="bell" [attr.aria-label]="label()" [attr.aria-expanded]="open()"
      aria-haspopup="true" (click)="toggle()">
      <span aria-hidden="true">🔔</span>
      @if (unread() > 0) { <span class="badge" data-testid="badge">{{ unread() }}</span> }
    </button>
    @if (open()) {
      <section class="panel" aria-label="Notifications">
        <app-view-state [state]="state()" emptyMessage="You are all caught up." (retry)="load()">
          <ul>
            @for (item of items(); track item.id) {
              <li>
                <button type="button" data-testid="item" (click)="read(item)">
                  <span class="title">{{ item.title }}</span>
                  <span class="body">{{ item.body }}</span>
                  @if (!item.read_at) { <app-status-chip kind="info" label="New" /> }
                </button>
              </li>
            }
          </ul>
          <button type="button" class="all" data-testid="mark-all" (click)="readAll()">Mark all as read</button>
        </app-view-state>
      </section>
    }
  `,
  styles: `
    :host { position: relative; display: inline-block; }
    .bell { position: relative; min-width: 44px; min-height: 44px; border: 1px solid var(--color-separator);
      border-radius: var(--radius-row); background: var(--color-card); cursor: pointer; font-size: 18px; }
    .badge { position: absolute; top: -6px; right: -6px; min-width: 20px; height: 20px; border-radius: 10px; padding: 0 4px;
      background: var(--color-accent); color: #fff; font: var(--text-footnote); line-height: 20px; text-align: center; }
    .panel { position: absolute; right: 0; top: 52px; width: 360px; max-height: 480px; overflow: auto; z-index: 10;
      background: var(--color-card); border-radius: var(--radius-card); box-shadow: 0 8px 24px rgb(0 0 0 / 16%); padding: 8px; }
    ul { list-style: none; margin: 0; padding: 0; }
    li button { display: flex; flex-direction: column; align-items: flex-start; gap: 2px; width: 100%; min-height: 44px; padding: 8px;
      border: 0; border-bottom: 1px solid var(--color-separator); background: transparent; text-align: left; cursor: pointer; }
    .title { font: var(--text-body); color: var(--color-label); }
    .body { font: var(--text-subhead); color: var(--color-secondary); }
    .all { width: 100%; min-height: 44px; margin-top: 8px; border: 1px solid var(--color-separator); border-radius: var(--radius-row);
      background: var(--color-card); color: var(--color-accent); font: var(--text-headline); cursor: pointer; }
    button:focus-visible { outline: 2px solid var(--color-accent); outline-offset: 2px; }
  `,
})
export class NotificationBellComponent implements OnInit {
  private readonly service = inject(NotificationService);

  readonly state = signal<LoadState<AppNotification[]>>({ status: 'loading' });
  readonly open = signal(false);
  readonly items = computed(() => {
    const s = this.state();
    return s.status === 'success' ? s.data : [];
  });
  readonly unread = computed(() => this.items().filter((n) => !n.read_at).length);
  readonly label = computed(() => `Notifications, ${this.unread() === 0 ? 'none' : this.unread()} unread`);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.state.set({ status: 'loading' });
    this.service.list().subscribe({
      next: (page) => this.state.set(page.data.length === 0 ? { status: 'empty' } : { status: 'success', data: page.data }),
      error: (error: unknown) => this.state.set({ status: 'error', error: toAppError(error) }),
    });
  }

  toggle(): void {
    this.open.update((value) => !value);
  }

  read(item: AppNotification): void {
    if (item.read_at) return;
    this.service.markRead(item.id).subscribe((updated) => this.replace(updated));
  }

  readAll(): void {
    this.items().filter((n) => !n.read_at).forEach((n) => this.read(n));
  }

  @HostListener('keydown.escape')
  close(): void {
    this.open.set(false);
  }

  private replace(updated: AppNotification): void {
    this.state.update((s) =>
      s.status === 'success' ? { status: 'success', data: s.data.map((n) => (n.id === updated.id ? updated : n)) } : s,
    );
  }
}
