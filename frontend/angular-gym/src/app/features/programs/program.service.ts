import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, map } from 'rxjs';
import { apiUrl } from '../../core/api/api.config';
import type { components } from '../../core/api/generated/gym-api';
import { AuthService } from '../../core/auth/auth.service';

export type Program = components['schemas']['Program'];
export type ProgramDayInput = components['schemas']['ProgramDayInput'];
export type ProgramUpdate = components['schemas']['ProgramUpdate'];
export type ProgramCreate = components['schemas']['ProgramCreate'];

/** One muscle's hard sets for one week, with the low / ok / high flag from the backend. */
export interface MuscleVolume {
  week_no: number;
  muscle_id: number;
  muscle_code: string;
  muscle_name: string;
  sets: number;
  status: 'low' | 'ok' | 'high';
}

export type ProgramWithVolume = Program & { weekly_volume?: MuscleVolume[] };

/** Programs of the active gym (/gyms/{gym_id}/programs). */
@Injectable({ providedIn: 'root' })
export class ProgramService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  list(): Observable<Program[]> {
    const base = this.base();
    if (!base) return EMPTY;
    return this.http.get<{ data: Program[] }>(`${base}?limit=100`).pipe(map((page) => page.data));
  }

  get(id: string): Observable<ProgramWithVolume> {
    const base = this.base();
    return base ? this.http.get<ProgramWithVolume>(`${base}/${id}`) : EMPTY;
  }

  create(program: ProgramCreate): Observable<ProgramWithVolume> {
    const base = this.base();
    return base ? this.http.post<ProgramWithVolume>(base, program) : EMPTY;
  }

  update(id: string, change: ProgramUpdate): Observable<ProgramWithVolume> {
    const base = this.base();
    return base ? this.http.patch<ProgramWithVolume>(`${base}/${id}`, change) : EMPTY;
  }

  /** Copies a program: for a client when [clientId] is given, otherwise as a new template. */
  clone(
    id: string,
    copy: { client_id?: string; name?: string } = {},
  ): Observable<ProgramWithVolume> {
    const base = this.base();
    return base ? this.http.post<ProgramWithVolume>(`${base}/${id}/clone`, copy) : EMPTY;
  }

  replaceDays(id: string, days: ProgramDayInput[]): Observable<ProgramWithVolume> {
    const base = this.base();
    return base ? this.http.put<ProgramWithVolume>(`${base}/${id}/days`, { days }) : EMPTY;
  }

  private base(): string | null {
    const gym = this.auth.activeGymId();
    return gym ? apiUrl(`/gyms/${gym}/programs`) : null;
  }
}
