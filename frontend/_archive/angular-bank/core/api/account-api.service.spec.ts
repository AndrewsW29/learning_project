import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AccountApiService } from './account-api.service';

describe('AccountApiService', () => {
  let service: AccountApiService;
  let controller: HttpTestingController;
  const account = { numero_cuenta: '478758', tipo_cuenta: 'Ahorro', saldo_inicial: 2000 };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AccountApiService);
    controller = TestBed.inject(HttpTestingController);
  });
  afterEach(() => controller.verify());

  it('lists and gets accounts', () => {
    service.list().subscribe();
    expect(controller.expectOne('/api/cuentas').request.method).toBe('GET');
    service.get(7).subscribe();
    expect(controller.expectOne('/api/cuentas/7').request.method).toBe('GET');
  });

  it('creates, updates and deletes', () => {
    service.create(account).subscribe();
    expect(controller.expectOne('/api/cuentas').request.method).toBe('POST');
    service.update(7, account).subscribe();
    expect(controller.expectOne('/api/cuentas/7').request.method).toBe('PUT');
    service.delete(7).subscribe();
    expect(controller.expectOne('/api/cuentas/7').request.method).toBe('DELETE');
  });
});
