import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ClientApiService } from '../../../core/api/client-api.service';
import { AppError } from '../../../core/error/app-error';
import { ClientListComponent } from './client-list.component';

const jose = { id: 1, persona: { nombre: 'Jose Lema', genero: 'Masculino', edad: 30, identificacion: '1234', direccion: 'Otavalo', telefono: '098' }, estado: 'true' as const };
const ana = { id: 2, persona: { nombre: 'Ana Paz', genero: 'Femenino', edad: 22, identificacion: '9999', direccion: 'Quito', telefono: '099' }, estado: 'false' as const };

function setup(list: () => unknown) {
  TestBed.configureTestingModule({
    imports: [ClientListComponent],
    providers: [provideRouter([]), { provide: ClientApiService, useValue: { list } }],
  });
  const fixture = TestBed.createComponent(ClientListComponent);
  fixture.detectChanges();
  return fixture;
}
const html = (f: { nativeElement: HTMLElement }) => f.nativeElement;

describe('ClientListComponent', () => {
  it('shows clients on success', () => {
    const fixture = setup(() => of([jose, ana]));
    expect(html(fixture).textContent).toContain('Jose Lema');
    expect(html(fixture).textContent).toContain('Ana Paz');
  });

  it('filters by identificacion', () => {
    const fixture = setup(() => of([jose, ana]));
    fixture.componentInstance.search.set('9999');
    fixture.detectChanges();
    expect(html(fixture).textContent).not.toContain('Jose Lema');
    expect(html(fixture).textContent).toContain('Ana Paz');
  });

  it('shows the empty state with a create action', () => {
    const fixture = setup(() => of([]));
    expect(html(fixture).querySelector('[data-testid=empty-state]')).toBeTruthy();
    expect(html(fixture).textContent).toContain('Nuevo cliente');
  });

  it('shows the unavailable state and Retry reloads', () => {
    let fail = true;
    const fixture = setup(() => (fail ? throwError(() => new AppError('unavailable', 'x')) : of([jose])));
    expect(html(fixture).querySelector('[data-testid=error-state]')).toBeTruthy();
    fail = false;
    fixture.componentInstance.loader.load();
    fixture.detectChanges();
    expect(html(fixture).textContent).toContain('Jose Lema');
  });
});
