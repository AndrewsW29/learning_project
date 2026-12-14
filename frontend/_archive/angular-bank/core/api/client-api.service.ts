import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Client, WriteResponse } from '../models/models';
import { apiUrl } from './api.config';

@Injectable({ providedIn: 'root' })
export class ClientApiService {
  private readonly http = inject(HttpClient);
  private readonly base = apiUrl('/api/clientes');

  list(): Observable<Client[]> { return this.http.get<Client[]>(this.base); }
  /** GET /api/clientes/?identificacion=... */
  findByNationalId(nationalId: string): Observable<Client> {
    return this.http.get<Client>(`${this.base}/`, { params: new HttpParams().set('identificacion', nationalId) });
  }
  get(id: number): Observable<Client> { return this.http.get<Client>(`${this.base}/${id}`); }
  create(client: Client): Observable<Client> { return this.http.post<Client>(this.base, client); }
  update(id: number, client: Client): Observable<Client> { return this.http.put<Client>(`${this.base}/${id}`, client); }
  delete(id: number): Observable<WriteResponse> { return this.http.delete<WriteResponse>(`${this.base}/${id}`); }
}
