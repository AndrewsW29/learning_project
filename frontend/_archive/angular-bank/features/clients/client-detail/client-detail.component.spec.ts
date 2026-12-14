import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ClientApiService } from '../../../core/api/client-api.service';
import { ClientDetailComponent } from './client-detail.component';

const jose = { id: 1, persona: { nombre: 'Jose Lema', genero: 'Masculino', edad: 30, identificacion: '1234', direccion: 'Otavalo', telefono: '098' }, estado: 'true' as const };

function setup(api: object, confirmed: boolean) {
  const open = jasmine.createSpy('open').and.returnValue({ afterClosed: () => of(confirmed) });
  TestBed.configureTestingModule({
    imports: [ClientDetailComponent, NoopAnimationsModule],
    providers: [
      provideRouter([]),
      { provide: ClientApiService, useValue: api },
      { provide: MatDialog, useValue: { open } },
      { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '1' } } } },
    ],
  });
  const fixture = TestBed.createComponent(ClientDetailComponent);
  fixture.detectChanges();
  return { fixture, open };
}

describe('ClientDetailComponent', () => {
  it('shows the client', () => {
    const { fixture } = setup({ get: () => of(jose) }, false);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Jose Lema');
  });

  it('asks for confirmation naming the client before deleting', async () => {
    const del = jasmine.createSpy('delete').and.returnValue(of({ mensaje: 'ok' }));
    const { fixture, open } = setup({ get: () => of(jose), delete: del }, true);
    await fixture.componentInstance.remove();
    expect(open.calls.mostRecent().args[1].data.message).toContain('Jose Lema');
    expect(del).toHaveBeenCalledWith(1);
  });

  it('does not delete when the user cancels', async () => {
    const del = jasmine.createSpy('delete');
    const { fixture } = setup({ get: () => of(jose), delete: del }, false);
    await fixture.componentInstance.remove();
    expect(del).not.toHaveBeenCalled();
  });
});
