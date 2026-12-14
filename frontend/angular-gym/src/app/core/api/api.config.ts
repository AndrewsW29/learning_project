import { environment } from '../../../environments/environment';

/** All calls go through the api-gateway (`/api/...`); nginx or the dev proxy forwards them. */
export const apiUrl = (path: string): string => `${environment.apiBaseUrl}${path}`;
