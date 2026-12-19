import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { EMPTY, Observable, map, tap } from 'rxjs';
import { apiUrl } from '../../../core/api/api.config';
import type { components } from '../../../core/api/generated/gym-api';
import { AuthService } from '../../../core/auth/auth.service';

export type HealthScreening = components['schemas']['HealthScreening'];
export type HealthScreeningCreate = components['schemas']['HealthScreeningCreate'];
export type ScreeningClearance = components['schemas']['ScreeningClearance'];

/** A client's health screenings (/gyms/{gym_id}/clients/{client_id}/screenings). */
@Injectable({ providedIn: 'root' })
export class ScreeningService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  /** Goes up whenever a screening or a clearance is saved, so every panel showing them can reload. */
  readonly revision = signal(0);

  list(clientId: string): Observable<HealthScreening[]> {
    const base = this.base(clientId);
    if (!base) return EMPTY;
    return this.http
      .get<{ data: HealthScreening[] }>(`${base}?limit=25`)
      .pipe(map((page) => page.data));
  }

  submit(clientId: string, screening: HealthScreeningCreate): Observable<HealthScreening> {
    const base = this.base(clientId);
    return base
      ? this.http.post<HealthScreening>(base, screening).pipe(tap(() => this.bump()))
      : EMPTY;
  }

  recordClearance(
    clientId: string,
    screeningId: string,
    clearance: ScreeningClearance,
  ): Observable<HealthScreening> {
    const base = this.base(clientId);
    if (!base) return EMPTY;
    return this.http
      .post<HealthScreening>(`${base}/${screeningId}/clearance`, clearance)
      .pipe(tap(() => this.bump()));
  }

  private bump(): void {
    this.revision.update((n) => n + 1);
  }

  private base(clientId: string): string | null {
    const gym = this.auth.activeGymId();
    return gym ? apiUrl(`/gyms/${gym}/clients/${clientId}/screenings`) : null;
  }
}
