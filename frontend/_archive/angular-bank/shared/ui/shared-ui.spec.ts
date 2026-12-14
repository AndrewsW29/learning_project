import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA } from '@angular/material/dialog';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { AppError } from '../../core/error/app-error';
import { LoadState } from '../../core/state/load-state';
import { ConfirmDialogComponent } from './confirm-dialog.component';
import { EmptyStateComponent } from './empty-state.component';
import { ServiceUnavailableComponent } from './service-unavailable.component';
import { SkeletonComponent } from './skeleton.component';
import { StateHostComponent } from './state-host.component';
import { StatusChipComponent } from './status-chip.component';

const text = (fixture: ComponentFixture<unknown>) => (fixture.nativeElement as HTMLElement).textContent ?? '';

describe('shared ui', () => {
  beforeEach(() => TestBed.configureTestingModule({ imports: [NoopAnimationsModule] }));

  it('empty state shows the action and emits it', () => {
    const fixture = TestBed.createComponent(EmptyStateComponent);
    fixture.componentRef.setInput('actionLabel', 'Nuevo cliente');
    let clicked = false;
    fixture.componentInstance.action.subscribe(() => (clicked = true));
    fixture.detectChanges();
    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    expect(clicked).toBeTrue();
  });

  it('skeleton exposes a status role with a label', () => {
    const fixture = TestBed.createComponent(SkeletonComponent);
    fixture.detectChanges();
    const el = fixture.nativeElement.querySelector('[role=status]') as HTMLElement;
    expect(el.getAttribute('aria-label')).toBe('Cargando…');
  });

  it('status chip shows Activo / Inactivo with text, not color alone', () => {
    const fixture = TestBed.createComponent(StatusChipComponent);
    fixture.componentRef.setInput('active', true);
    fixture.detectChanges();
    expect(text(fixture)).toContain('Activo');
    fixture.componentRef.setInput('active', false);
    fixture.detectChanges();
    expect(text(fixture)).toContain('Inactivo');
  });

  it('service-unavailable renders offline and unavailable variants and emits retry', () => {
    const fixture = TestBed.createComponent(ServiceUnavailableComponent);
    fixture.componentRef.setInput('error', new AppError('network', 'x'));
    fixture.detectChanges();
    expect(text(fixture)).toContain('Sin conexión');
    fixture.componentRef.setInput('error', new AppError('unavailable', 'x'));
    fixture.detectChanges();
    expect(text(fixture)).toContain('Servicio no disponible');
    let retried = false;
    fixture.componentInstance.retry.subscribe(() => (retried = true));
    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    expect(retried).toBeTrue();
  });

  it('confirm dialog names the item', async () => {
    TestBed.overrideProvider(MAT_DIALOG_DATA, { useValue: { title: 'Eliminar cliente', message: '¿Eliminar a Jose Lema? Esta acción no se puede deshacer.' } });
    const fixture = TestBed.createComponent(ConfirmDialogComponent);
    fixture.detectChanges();
    expect(text(fixture)).toContain('Jose Lema');
  });

  it('state host switches between the four states', () => {
    @Component({
      standalone: true,
      imports: [StateHostComponent],
      template: `<app-state-host [state]="state()"><p id="content">ok</p></app-state-host>`,
    })
    class HostComponent { state = signal<LoadState<number[]>>({ status: 'loading' }); }

    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid=skeleton]')).toBeTruthy();
    fixture.componentInstance.state.set({ status: 'empty' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid=empty-state]')).toBeTruthy();
    fixture.componentInstance.state.set({ status: 'error', error: new AppError('unavailable', 'x') });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid=error-state]')).toBeTruthy();
    fixture.componentInstance.state.set({ status: 'success', data: [1] });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#content')).toBeTruthy();
  });
});
