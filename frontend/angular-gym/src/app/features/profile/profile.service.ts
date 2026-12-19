import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { apiUrl } from '../../core/api/api.config';
import type { components } from '../../core/api/generated/gym-api';

export type CurrentUser = components['schemas']['CurrentUser'];
export type UserProfile = components['schemas']['User'];
export type ProfileUpdate = components['schemas']['UserUpdate'];

/** The signed-in person (GET and PATCH /me). */
@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);

  me(): Observable<CurrentUser> {
    return this.http.get<CurrentUser>(apiUrl('/me'));
  }

  update(change: ProfileUpdate): Observable<UserProfile> {
    return this.http.patch<UserProfile>(apiUrl('/me'), change);
  }
}
