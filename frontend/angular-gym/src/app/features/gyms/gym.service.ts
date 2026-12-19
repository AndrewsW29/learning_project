import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import type { components } from '../../core/api/generated/gym-api';
import { apiUrl } from '../../core/api/api.config';

export type Gym = components['schemas']['Gym'];
export type GymCreate = components['schemas']['GymCreate'];

/** Platform-admin gym calls (GET and POST /gyms). */
@Injectable({ providedIn: 'root' })
export class GymService {
  private readonly http = inject(HttpClient);

  list(query?: string): Observable<Gym[]> {
    const search = query?.trim() ? `&q=${encodeURIComponent(query.trim())}` : '';
    return this.http
      .get<{ data: Gym[] }>(apiUrl(`/gyms?limit=100${search}`))
      .pipe(map((page) => page.data));
  }

  create(gym: GymCreate): Observable<Gym> {
    return this.http.post<Gym>(apiUrl('/gyms'), gym);
  }
}
