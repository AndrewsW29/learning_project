import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable, map } from 'rxjs';
import { apiUrl } from '../../../core/api/api.config';
import type { components } from '../../../core/api/generated/gym-api';
import { AuthService } from '../../../core/auth/auth.service';

export type StaffAssignment = components['schemas']['StaffAssignment'];
export type StaffAssignmentCreate = components['schemas']['StaffAssignmentCreate'];

/** Who looks after a client (/gyms/{gym_id}/clients/{client_id}/staff). */
@Injectable({ providedIn: 'root' })
export class StaffAssignmentService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  list(clientId: string): Observable<StaffAssignment[]> {
    const base = this.base(clientId);
    if (!base) return EMPTY;
    return this.http
      .get<{ data: StaffAssignment[] }>(`${base}?limit=100`)
      .pipe(map((page) => page.data));
  }

  assign(clientId: string, assignment: StaffAssignmentCreate): Observable<StaffAssignment> {
    const base = this.base(clientId);
    return base ? this.http.post<StaffAssignment>(base, assignment) : EMPTY;
  }

  endOn(clientId: string, assignmentId: string, endsOn: string): Observable<StaffAssignment> {
    const base = this.base(clientId);
    return base
      ? this.http.patch<StaffAssignment>(`${base}/${assignmentId}`, { ends_on: endsOn })
      : EMPTY;
  }

  private base(clientId: string): string | null {
    const gym = this.auth.activeGymId();
    return gym ? apiUrl(`/gyms/${gym}/clients/${clientId}/staff`) : null;
  }
}
