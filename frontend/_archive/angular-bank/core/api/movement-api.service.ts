import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Movement, WriteResponse, formatDay } from '../models/models';
import { apiUrl } from './api.config';

@Injectable({ providedIn: 'root' })
export class MovementApiService {
  private readonly http = inject(HttpClient);
  private readonly base = apiUrl('/api/movimientos');

  list(): Observable<Movement[]> { return this.http.get<Movement[]>(this.base); }
  get(id: number): Observable<Movement> { return this.http.get<Movement>(`${this.base}/${id}`); }
  create(movement: Movement): Observable<Movement> { return this.http.post<Movement>(this.base, movement); }
  update(id: number, movement: Movement): Observable<Movement> { return this.http.put<Movement>(`${this.base}/${id}`, movement); }
  delete(id: number): Observable<WriteResponse> { return this.http.delete<WriteResponse>(`${this.base}/${id}`); }

  /** GET /api/movimientos/reporte?fechaInicio=yyyy-MM-dd&fechaFin=yyyy-MM-dd */
  report(from: Date, to: Date): Observable<Movement[]> {
    const params = new HttpParams().set('fechaInicio', formatDay(from)).set('fechaFin', formatDay(to));
    return this.http.get<Movement[]>(`${this.base}/reporte`, { params });
  }
}
