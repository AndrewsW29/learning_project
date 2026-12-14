import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ShellComponent } from './shell.component';

describe('ShellComponent', () => {
  it('renders the five destinations in Spanish', () => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    for (const label of ['Inicio', 'Clientes', 'Cuentas', 'Movimientos', 'Reporte']) expect(text).toContain(label);
  });

  it('shows the offline banner when the browser goes offline', () => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const fixture = TestBed.createComponent(ShellComponent);
    fixture.detectChanges();
    window.dispatchEvent(new Event('offline'));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid=offline-banner]')).toBeTruthy();
  });
});
