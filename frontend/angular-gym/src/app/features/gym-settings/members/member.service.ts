import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, map } from 'rxjs';
import { apiUrl } from '../../../core/api/api.config';
import type { components } from '../../../core/api/generated/gym-api';
import { AuthService } from '../../../core/auth/auth.service';

export type Membership = components['schemas']['Membership'];
export type MembershipInvite = components['schemas']['MembershipInvite'];
export type MembershipUpdate = components['schemas']['MembershipUpdate'];

/** Staff of the active gym (/gyms/{gym_id}/members). Clients are created from the Clients page, not here. */
@Injectable({ providedIn: 'root' })
export class MemberService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  list(): Observable<Membership[]> {
    const base = this.base();
    if (!base) return EMPTY;
    return this.http
      .get<{ data: Membership[] }>(`${base}?limit=100`)
      .pipe(map((page) => page.data.filter((member) => member.role !== 'client')));
  }

  invite(invite: MembershipInvite): Observable<Membership> {
    const base = this.base();
    return base ? this.http.post<Membership>(base, invite) : EMPTY;
  }

  update(id: string, change: MembershipUpdate): Observable<Membership> {
    const base = this.base();
    return base ? this.http.patch<Membership>(`${base}/${id}`, change) : EMPTY;
  }

  private base(): string | null {
    const gym = this.auth.activeGymId();
    return gym ? apiUrl(`/gyms/${gym}/members`) : null;
  }
}
