import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ClientApiService } from '../../../core/api/client-api.service';
import { AppError } from '../../../core/error/app-error';
import { ClientFormComponent } from './client-form.component';

function setup(api: Partial<Record<keyof ClientApiService, unknown>> = {}) {
  TestBed.configureTestingModule({
    imports: [ClientFormComponent, NoopAnimationsModule],
    providers: [provideRouter([]), { provide: ClientApiService, useValue: api }],
  });
  const fixture = TestBed.createComponent(ClientFormComponent);
  fixture.detectChanges();
  return fixture;
}

const validValues = { nombre: 'Jose Lema', genero: 'Masculino', edad: '30', identificacion: '1234', direccion: 'Otavalo', telefono: '098254785', password: '1234', estado: true };

describe('ClientFormComponent', () => {
  it('is invalid when empty and shows an error only after the field is touched', () => {
    const fixture = setup();
    const component = fixture.componentInstance;
    expect(component.form.invalid).toBeTrue();
    component.form.get('nombre')!.setValue('a');
    component.form.get('nombre')!.markAsTouched();
    expect(component.err('nombre')).toBe('Por favor insertar un nombre correcto.');
  });

  it('clears the error as soon as the value is valid', () => {
    const component = setup().componentInstance;
    component.form.get('nombre')!.setValue('a');
    component.form.get('nombre')!.markAsTouched();
    component.form.get('nombre')!.setValue('ab');
    expect(component.err('nombre')).toBeNull();
  });

  it('does not call the backend when invalid', () => {
    const create = jasmine.createSpy('create');
    setup({ create }).componentInstance.submit();
    expect(create).not.toHaveBeenCalled();
  });

  it('creates the client with Spanish keys when valid', () => {
    const create = jasmine.createSpy('create').and.returnValue(of({}));
    const component = setup({ create }).componentInstance;
    component.form.setValue(validValues);
    component.submit();
    const sent = create.calls.mostRecent().args[0];
    expect(sent.persona.nombre).toBe('Jose Lema');
    expect(sent.persona.edad).toBe(30);
    expect(sent.contraseña).toBe('1234');
  });

  it('shows the backend message when saving fails', () => {
    const create = jasmine.createSpy('create').and.returnValue(throwError(() => new AppError('validation', 'Cliente ya existe')));
    const component = setup({ create }).componentInstance;
    component.form.setValue(validValues);
    component.submit();
    expect(component.submitError()?.message).toBe('Cliente ya existe');
    expect(component.saving()).toBeFalse();
  });
});
