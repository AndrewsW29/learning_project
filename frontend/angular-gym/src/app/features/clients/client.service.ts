import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, map } from 'rxjs';
import { apiUrl } from '../../core/api/api.config';
import type { components } from '../../core/api/generated/gym-api';
import { AuthService } from '../../core/auth/auth.service';

export type Client = components['schemas']['Client'];
export type ClientCreate = components['schemas']['ClientCreate'];
export type ClientUpdate = components['schemas']['ClientUpdate'];

/** Clients of the active gym (/gyms/{gym_id}/clients). */
@Injectable({ providedIn: 'root' })
export class ClientService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  list(query?: string): Observable<Client[]> {
    const base = this.base();
    if (!base) return EMPTY;
    const search = query?.trim() ? `&q=${encodeURIComponent(query.trim())}` : '';
    return this.http
      .get<{ data: Client[] }>(`${base}?limit=100${search}`)
      .pipe(map((page) => page.data));
  }

  get(id: string): Observable<Client> {
    const base = this.base();
    return base ? this.http.get<Client>(`${base}/${id}`) : EMPTY;
  }

  create(client: ClientCreate): Observable<Client> {
    const base = this.base();
    return base ? this.http.post<Client>(base, client) : EMPTY;
  }

  update(id: string, change: ClientUpdate): Observable<Client> {
    const base = this.base();
    return base ? this.http.patch<Client>(`${base}/${id}`, change) : EMPTY;
  }

  private base(): string | null {
    const gym = this.auth.activeGymId();
    return gym ? apiUrl(`/gyms/${gym}/clients`) : null;
  }
}
