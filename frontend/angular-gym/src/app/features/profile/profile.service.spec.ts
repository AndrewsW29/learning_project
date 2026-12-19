import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { apiUrl } from '../../core/api/api.config';
import { ProfileService } from './profile.service';

describe('ProfileService', () => {
  let controller: HttpTestingController;
  let service: ProfileService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ProfileService);
  });

  it('reads me', () => {
    service.me().subscribe();
    const request = controller.expectOne(apiUrl('/me'));
    expect(request.request.method).toBe('GET');
    request.flush({});
  });

  it('patches only what is sent', () => {
    service.update({ display_units: 'imperial' }).subscribe();
    const request = controller.expectOne(apiUrl('/me'));
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ display_units: 'imperial' });
    request.flush({});
  });
});
