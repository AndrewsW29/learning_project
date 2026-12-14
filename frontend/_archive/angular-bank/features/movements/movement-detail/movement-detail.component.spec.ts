import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { MovementApiService } from '../../../core/api/movement-api.service';
import { MovementDetailComponent } from './movement-detail.component';

const movement = { id: 9, tipo_movimiento: 'Transferencia', cuenta_receptora: '225487', tipo_cuenta_receptora: 'Corriente', valor: 150.5, fecha_transferencia: '2026-01-15 10:30:00' };

describe('MovementDetailComponent', () => {
  function setup(confirmed: boolean, del = jasmine.createSpy('delete').and.returnValue(of({ mensaje: 'ok' }))) {
    const open = jasmine.createSpy('open').and.returnValue({ afterClosed: () => of(confirmed) });
    TestBed.configureTestingModule({
      imports: [MovementDetailComponent, NoopAnimationsModule],
      providers: [
        provideRouter([]),
        { provide: MovementApiService, useValue: { get: () => of(movement), delete: del } },
        { provide: MatDialog, useValue: { open } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '9' } } } },
      ],
    });
    const fixture = TestBed.createComponent(MovementDetailComponent);
    fixture.detectChanges();
    return { fixture, open, del };
  }

  it('shows the movement', () => {
    const { fixture } = setup(false);
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('225487');
    expect(text).toContain('150.50');
  });

  it('deletes only after confirmation naming the movement', async () => {
    const { fixture, open, del } = setup(true);
    await fixture.componentInstance.remove();
    expect(open.calls.mostRecent().args[1].data.message).toContain('225487');
    expect(del).toHaveBeenCalledWith(9);
  });
});
