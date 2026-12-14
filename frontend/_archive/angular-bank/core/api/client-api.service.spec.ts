import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ClientApiService } from './client-api.service';

describe('ClientApiService', () => {
  let service: ClientApiService;
  let controller: HttpTestingController;
  const client = { persona: { nombre: 'Ana', genero: 'Femenino', edad: 20, identificacion: '55', direccion: 'Quito', telefono: '099' } };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ClientApiService);
    controller = TestBed.inject(HttpTestingController);
  });
  afterEach(() => controller.verify());

  it('lists clients', () => {
    service.list().subscribe((items) => expect(items.length).toBe(1));
    const req = controller.expectOne('/api/clientes');
    expect(req.request.method).toBe('GET');
    req.flush([client]);
  });

  it('searches by identificacion with a trailing slash', () => {
    service.findByNationalId('1234').subscribe();
    const req = controller.expectOne((r) => r.url === '/api/clientes/');
    expect(req.request.params.get('identificacion')).toBe('1234');
    req.flush(client);
  });

  it('gets, creates, updates and deletes', () => {
    service.get(1).subscribe();
    expect(controller.expectOne('/api/clientes/1').request.method).toBe('GET');
    service.create(client).subscribe();
    const post = controller.expectOne('/api/clientes');
    expect(post.request.method).toBe('POST');
    expect(post.request.body.persona.nombre).toBe('Ana');
    service.update(1, client).subscribe();
    expect(controller.match('/api/clientes/1').pop()?.request.method).toBe('PUT');
    service.delete(1).subscribe();
    expect(controller.match('/api/clientes/1').pop()?.request.method).toBe('DELETE');
  });
});
