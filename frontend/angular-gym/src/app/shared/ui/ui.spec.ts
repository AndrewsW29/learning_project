import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AppError } from '../../core/error/app-error';
import { LoadState } from '../../core/state/load-state';
import { SegmentedTabsComponent } from './segmented-tabs.component';
import { StatTileComponent } from './stat-tile.component';
import { StatusChipComponent } from './status-chip.component';
import { ViewStateComponent } from './view-state.component';

describe('StatusChipComponent', () => {
  it('always shows the label, so colour is never the only signal', () => {
    const fixture = TestBed.createComponent(StatusChipComponent);
    fixture.componentRef.setInput('kind', 'safety');
    fixture.componentRef.setInput('label', 'Clearance needed');
    fixture.detectChanges();

    const chip = fixture.nativeElement.querySelector('.chip') as HTMLElement;
    expect(chip.textContent).toContain('Clearance needed');
    expect(chip.classList).toContain('chip--safety');
  });
});

describe('StatTileComponent', () => {
  it('shows label, value and hint', () => {
    const fixture = TestBed.createComponent(StatTileComponent);
    fixture.componentRef.setInput('label', 'Active clients');
    fixture.componentRef.setInput('value', '24');
    fixture.componentRef.setInput('hint', '3 need review');
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Active clients');
    expect(text).toContain('24');
    expect(text).toContain('3 need review');
  });
});

describe('SegmentedTabsComponent', () => {
  const tabs = [
    { id: 'weight', label: 'Weight' },
    { id: 'body-fat', label: 'Body fat' },
    { id: 'strength', label: 'Strength' },
  ];

  function create(selected = 'weight') {
    const fixture = TestBed.createComponent(SegmentedTabsComponent);
    fixture.componentRef.setInput('tabs', tabs);
    fixture.componentRef.setInput('selected', selected);
    fixture.detectChanges();
    return fixture;
  }

  it('marks the selected tab for assistive technology', () => {
    const buttons = create('body-fat').nativeElement.querySelectorAll('[role=tab]') as NodeListOf<HTMLElement>;

    expect(Array.from(buttons).map((b) => b.getAttribute('aria-selected'))).toEqual(['false', 'true', 'false']);
  });

  it('emits the tab that was clicked', () => {
    const fixture = create();
    const picked: string[] = [];
    fixture.componentInstance.selectedChange.subscribe((id) => picked.push(id));

    (fixture.nativeElement.querySelectorAll('[role=tab]')[2] as HTMLElement).click();

    expect(picked).toEqual(['strength']);
  });

  it('moves with the arrow keys', () => {
    const fixture = create();
    const picked: string[] = [];
    fixture.componentInstance.selectedChange.subscribe((id) => picked.push(id));
    const selectedTab = fixture.nativeElement.querySelector('[role=tab][aria-selected=true]') as HTMLElement;

    selectedTab.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));

    expect(picked).toEqual(['body-fat']);
  });
});

@Component({
  standalone: true,
  imports: [ViewStateComponent],
  template: `<app-view-state [state]="state" emptyMessage="No clients yet" emptyActionLabel="Add client"
    (retry)="retries = retries + 1" (emptyAction)="added = true"><p id="content">Loaded</p></app-view-state>`,
})
class HostComponent {
  state: LoadState<string> = { status: 'loading' };
  retries = 0;
  added = false;
}

describe('ViewStateComponent', () => {
  function render(state: LoadState<string>) {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.componentInstance.state = state;
    fixture.detectChanges();
    return fixture;
  }
  const text = (f: { nativeElement: HTMLElement }) => f.nativeElement.textContent ?? '';

  it('announces loading politely', () => {
    const fixture = render({ status: 'loading' });
    expect(fixture.nativeElement.querySelector('[role=status]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('#content')).toBeNull();
  });

  it('shows the empty message and its action', () => {
    const fixture = render({ status: 'empty' });
    expect(text(fixture)).toContain('No clients yet');
    (fixture.nativeElement.querySelector('[data-testid=empty-action]') as HTMLElement).click();
    expect(fixture.componentInstance.added).toBeTrue();
  });

  it('shows the error with its request id and a Retry that works', () => {
    const fixture = render({
      status: 'error',
      error: new AppError('server', 'Something went wrong. Try again.', { requestId: 'req_9' }),
    });
    expect(text(fixture)).toContain('Something went wrong. Try again.');
    expect(text(fixture)).toContain('req_9');
    (fixture.nativeElement.querySelector('[data-testid=retry]') as HTMLElement).click();
    expect(fixture.componentInstance.retries).toBe(1);
  });

  it('shows the content on success', () => {
    const fixture = render({ status: 'success', data: 'x' });
    expect(fixture.nativeElement.querySelector('#content')).toBeTruthy();
  });
});
