import { HttpErrorResponse } from '@angular/common/http';

/** Le service ou la Gateway ne répond pas, à distinguer d'un refus. */
export function isUnavailable(error: unknown): boolean {
  return error instanceof HttpErrorResponse && [0, 500, 502, 503, 504].includes(error.status);
}

export function hasStatus(error: unknown, status: number): error is HttpErrorResponse {
  return error instanceof HttpErrorResponse && error.status === status;
}

/** Message à afficher : celui du service quand il en donne un (ProblemDetail ou Keycloak), sinon fallback. */
export function errorMessage(error: unknown, fallback: string): string {
  if (!(error instanceof HttpErrorResponse)) return fallback;
  if (error.status === 401) return 'Votre session a expiré. Reconnectez-vous puis réessayez.';
  const detail = error.error?.detail ?? error.error?.errorMessage;
  if (typeof detail === 'string' && detail) return detail;
  if (error.status === 403) return 'Votre compte n’a pas le droit de faire cette action.';
  return fallback;
}
