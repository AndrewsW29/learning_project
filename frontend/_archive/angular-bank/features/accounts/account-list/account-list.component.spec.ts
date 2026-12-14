import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AccountApiService } from '../../../core/api/account-api.service';
import { AccountListComponent } from './account-list.component';

const account = { id: 7, numero_cuenta: '478758', tipo_cuenta: 'Ahorro', saldo_inicial: 2000, estado: 'true' as const };

function setup(api: object, confirmed = true) {
  const open = jasmine.createSpy('open').and.returnValue({ afterClosed: () => of(confirmed) });
  TestBed.configureTestingModule({
    imports: [AccountListComponent, NoopAnimationsModule],
    providers: [provideRouter([]), { provide: AccountApiService, useValue: api }, { provide: MatDialog, useValue: { open } }],
  });
  const fixture = TestBed.createComponent(AccountListComponent);
  fixture.detectChanges();
  return { fixture, open };
}

describe('AccountListComponent', () => {
  it('lists accounts with two-decimal balances', () => {
    const { fixture } = setup({ list: () => of([account]) });
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('478758');
    expect(text).toContain('2,000.00');
  });

  it('shows the empty state', () => {
    const { fixture } = setup({ list: () => of([]) });
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid=empty-state]')).toBeTruthy();
  });

  it('confirmation names the account before deleting', async () => {
    const del = jasmine.createSpy('delete').and.returnValue(of({ mensaje: 'ok' }));
    const { fixture, open } = setup({ list: () => of([account]), delete: del });
    await fixture.componentInstance.remove(account);
    expect(open.calls.mostRecent().args[1].data.message).toContain('478758');
    expect(del).toHaveBeenCalledWith(7);
  });
});
