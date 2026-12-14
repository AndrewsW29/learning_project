import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Account, WriteResponse } from '../models/models';
import { apiUrl } from './api.config';

@Injectable({ providedIn: 'root' })
export class AccountApiService {
  private readonly http = inject(HttpClient);
  private readonly base = apiUrl('/api/cuentas');

  list(): Observable<Account[]> { return this.http.get<Account[]>(this.base); }
  get(id: number): Observable<Account> { return this.http.get<Account>(`${this.base}/${id}`); }
  create(account: Account): Observable<Account> { return this.http.post<Account>(this.base, account); }
  update(id: number, account: Account): Observable<Account> { return this.http.put<Account>(`${this.base}/${id}`, account); }
  delete(id: number): Observable<WriteResponse> { return this.http.delete<WriteResponse>(`${this.base}/${id}`); }
}
