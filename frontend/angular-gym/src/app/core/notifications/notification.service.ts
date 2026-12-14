import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { EMPTY, Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import type { components } from '../api/generated/gym-api';
import { AuthService } from '../auth/auth.service';

export type AppNotification = components['schemas']['Notification'];
export interface NotificationPage {
  data: AppNotification[];
}

/** The signed-in person's notifications in the active gym (GET and POST under /gyms/{gym_id}/notifications). */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  list(): Observable<NotificationPage> {
    const base = this.base();
    return base ? this.http.get<NotificationPage>(`${base}?limit=25`) : EMPTY;
  }

  markRead(id: string): Observable<AppNotification> {
    const base = this.base();
    return base ? this.http.post<AppNotification>(`${base}/${id}/read`, null) : EMPTY;
  }

  private base(): string | null {
    const gym = this.auth.activeGymId();
    return gym ? `${environment.apiBaseUrl}/gyms/${gym}/notifications` : null;
  }
}
