import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MovementApiService } from './movement-api.service';

describe('MovementApiService', () => {
  let service: MovementApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(MovementApiService);
    controller = TestBed.inject(HttpTestingController);
  });
  afterEach(() => controller.verify());

  it('lists movements', () => {
    service.list().subscribe((items) => expect(items.length).toBe(1));
    const req = controller.expectOne('/api/movimientos');
    expect(req.request.method).toBe('GET');
    req.flush([{ id: 9, tipo_movimiento: 'Transferencia', cuenta_receptora: '1', tipo_cuenta_receptora: 'Ahorro' }]);
  });

  it('creates, updates and deletes with the right verbs and paths', () => {
    const body = { tipo_movimiento: 'Deposito', cuenta_receptora: '22', tipo_cuenta_receptora: 'Ahorro', valor: 5 };
    service.create(body).subscribe();
    expect(controller.expectOne('/api/movimientos').request.method).toBe('POST');
    service.update(9, body).subscribe();
    expect(controller.expectOne('/api/movimientos/9').request.method).toBe('PUT');
    service.delete(9).subscribe();
    expect(controller.expectOne('/api/movimientos/9').request.method).toBe('DELETE');
  });

  it('requests the report with fechaInicio and fechaFin', () => {
    service.report(new Date(2026, 0, 1), new Date(2026, 0, 31)).subscribe();
    const req = controller.expectOne((r) => r.url === '/api/movimientos/reporte');
    expect(req.request.params.get('fechaInicio')).toBe('2026-01-01');
    expect(req.request.params.get('fechaFin')).toBe('2026-01-31');
  });
});
