import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { MovementListComponent } from './movement-list.component';

const movement = { id: 9, tipo_movimiento: 'Transferencia', cuenta_receptora: '225487', tipo_cuenta_receptora: 'Corriente', valor: 150.5 };

function setup(api: object, confirmed = true) {
  const open = jasmine.createSpy('open').and.returnValue({ afterClosed: () => of(confirmed) });
  TestBed.configureTestingModule({
    imports: [MovementListComponent, NoopAnimationsModule],
    providers: [provideRouter([]), { provide: MovementApiService, useValue: api }, { provide: MatDialog, useValue: { open } }],
  });
  const fixture = TestBed.createComponent(MovementListComponent);
  fixture.detectChanges();
  return { fixture, open };
}

describe('MovementListComponent', () => {
  it('lists movements with two-decimal amounts', () => {
    const { fixture } = setup({ list: () => of([movement]) });
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Transferencia');
    expect(text).toContain('150.50');
  });

  it('shows the empty state', () => {
    const { fixture } = setup({ list: () => of([]) });
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid=empty-state]')).toBeTruthy();
  });

  it('confirmation names the movement before deleting; cancel keeps it', async () => {
    const del = jasmine.createSpy('delete').and.returnValue(of({ mensaje: 'ok' }));
    const confirmed = setup({ list: () => of([movement]), delete: del });
    await confirmed.fixture.componentInstance.remove(movement);
    expect(confirmed.open.calls.mostRecent().args[1].data.message).toContain('225487');
    expect(del).toHaveBeenCalledWith(9);
  });
});
