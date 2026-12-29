import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const API_PATHS = ['/bookings', '/matches', '/notifications', '/payments', '/seats', '/stadiums', '/tickets', '/users'];
// Liste des matchs, détail, tarifs et plan des places : lisibles sans compte
const PUBLIC_READS = /^\/(matches|matches\/\d+(\/prices)?|seats\/matches\/\d+)$/;

function needsToken(request: HttpRequest<unknown>): boolean {
  // Le jeton ne part que vers notre Gateway, jamais vers un autre site
  if (!API_PATHS.some(path => request.url === path || request.url.startsWith(`${path}/`))) return false;
  return !(request.method === 'GET' && PUBLIC_READS.test(request.url));
}

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!needsToken(request)) return next(request);

  const auth = inject(AuthService);
  return from(auth.getToken()).pipe(
    switchMap(token => {
      if (!token) return next(request);
      return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })).pipe(
        catchError((error: unknown) => {
          if (error instanceof HttpErrorResponse && error.status === 401) auth.endSession();
          return throwError(() => error);
        }),
      );
    }),
  );
};
