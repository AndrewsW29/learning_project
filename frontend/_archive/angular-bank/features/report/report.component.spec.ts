import { TestBed } from '@angular/core/testing';
import { provideNativeDateAdapter } from '@angular/material/core';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { of, throwError } from 'rxjs';
import { MovementApiService } from '../../core/api/movement-api.service';
import { AppError } from '../../core/error/app-error';
import { ReportComponent } from './report.component';

const movement = { id: 9, tipo_movimiento: 'Transferencia', cuenta_receptora: '225487', tipo_cuenta_receptora: 'Corriente', valor: 150.5, fecha_transferencia: '2026-01-15 10:30:00' };

function setup(report: unknown) {
  TestBed.configureTestingModule({
    imports: [ReportComponent, NoopAnimationsModule],
    providers: [provideNativeDateAdapter(), { provide: MovementApiService, useValue: { report } }],
  });
  const fixture = TestBed.createComponent(ReportComponent);
  fixture.detectChanges();
  return fixture;
}

describe('ReportComponent', () => {
  it('blocks an inverted range without calling the backend', () => {
    const report = jasmine.createSpy('report');
    const fixture = setup(report);
    fixture.componentInstance.range.setValue({ start: new Date(2026, 1, 1), end: new Date(2026, 0, 1) });
    fixture.componentInstance.run();
    expect(report).not.toHaveBeenCalled();
    expect(fixture.componentInstance.rangeError()).toContain('inicial');
  });

  it('shows the matching movements', () => {
    const fixture = setup(() => of([movement]));
    fixture.componentInstance.run();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid=report-rows]')?.textContent).toContain('225487');
  });

  it('shows an empty message when nothing matches', () => {
    const fixture = setup(() => of([]));
    fixture.componentInstance.run();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid=report-empty]')).toBeTruthy();
  });

  it('shows the unavailable state and Retry runs again', () => {
    let fail = true;
    const fixture = setup(() => (fail ? throwError(() => new AppError('unavailable', 'x')) : of([movement])));
    fixture.componentInstance.run();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid=error-state]')).toBeTruthy();
    fail = false;
    fixture.componentInstance.run();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid=report-rows]')).toBeTruthy();
  });
});
