import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, map } from 'rxjs';
import { apiUrl } from '../../../core/api/api.config';
import type { components } from '../../../core/api/generated/gym-api';
import { AuthService } from '../../../core/auth/auth.service';

export type Exercise = components['schemas']['Exercise'];
export type Equipment = components['schemas']['Equipment'];
export type Muscle = components['schemas']['Muscle'];
export type ExerciseCreate = components['schemas']['ExerciseCreate'];
export type ExerciseUpdate = components['schemas']['ExerciseUpdate'];

export interface ExerciseQuery {
  q?: string;
  equipment?: string;
  /** Hide movements that load this client's injured areas. */
  safeForClientId?: string;
}

/** The exercise library of the active gym (GET /gyms/{gym_id}/exercises, GET /equipment, and a client's injuries). */
@Injectable({ providedIn: 'root' })
export class ExerciseService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  search(query: ExerciseQuery): Observable<Exercise[]> {
    const gym = this.auth.activeGymId();
    if (!gym) return EMPTY;
    let params = new HttpParams().set('limit', '100');
    if (query.q?.trim()) params = params.set('q', query.q.trim());
    if (query.equipment) params = params.set('equipment', query.equipment);
    if (query.safeForClientId) params = params.set('safe_for_client_id', query.safeForClientId);
    return this.http
      .get<{ data: Exercise[] }>(apiUrl(`/gyms/${gym}/exercises`), { params })
      .pipe(map((page) => page.data));
  }

  equipment(): Observable<Equipment[]> {
    return this.http
      .get<{ data: Equipment[] }>(apiUrl('/equipment?limit=100'))
      .pipe(map((page) => page.data));
  }

  get(id: string): Observable<Exercise> {
    const base = this.base();
    return base ? this.http.get<Exercise>(`${base}/${id}`) : EMPTY;
  }

  muscles(): Observable<Muscle[]> {
    return this.http
      .get<{ data: Muscle[] }>(apiUrl('/muscles?limit=100'))
      .pipe(map((page) => page.data));
  }

  create(exercise: ExerciseCreate): Observable<Exercise> {
    const base = this.base();
    return base ? this.http.post<Exercise>(base, exercise) : EMPTY;
  }

  update(id: string, change: ExerciseUpdate): Observable<Exercise> {
    const base = this.base();
    return base ? this.http.patch<Exercise>(`${base}/${id}`, change) : EMPTY;
  }

  retire(id: string): Observable<void> {
    const base = this.base();
    return base ? this.http.delete<void>(`${base}/${id}`) : EMPTY;
  }

  clone(id: string, name?: string): Observable<Exercise> {
    const base = this.base();
    return base ? this.http.post<Exercise>(`${base}/${id}/clone`, name ? { name } : {}) : EMPTY;
  }

  private base(): string | null {
    const gym = this.auth.activeGymId();
    return gym ? apiUrl(`/gyms/${gym}/exercises`) : null;
  }

  /** Body regions of the client's injuries that are not resolved. */
  activeInjuryRegions(clientId: string): Observable<string[]> {
    const gym = this.auth.activeGymId();
    if (!gym) return EMPTY;
    return this.http
      .get<{ data: { body_region: string; status: string }[] }>(
        apiUrl(`/gyms/${gym}/clients/${clientId}/injuries?limit=100`),
      )
      .pipe(
        map((page) => page.data.filter((i) => i.status !== 'resolved').map((i) => i.body_region)),
      );
  }
}
