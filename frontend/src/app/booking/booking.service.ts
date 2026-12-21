import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import {
  BookingResponse,
  CreateBookingRequest,
  PaymentScenario,
  ProblemDetail,
} from './booking.models';

export class BookingApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly booking?: BookingResponse,
    readonly isOffline = false,
  ) {
    super(message);
    this.name = 'BookingApiError';
  }
}

function isProblemDetail(value: unknown): value is ProblemDetail {
  return (
    value !== null &&
    typeof value === 'object' &&
    typeof (value as ProblemDetail).detail === 'string'
  );
}

function isOfflineProxyError(err: HttpErrorResponse): boolean {
  if (err.status === 0) return true;
  if (isProblemDetail(err.error)) return false;
  return err.status === 500 || err.status === 502 || err.status === 503 || err.status === 504;
}

@Injectable({ providedIn: 'root' })
export class BookingService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/bookings';

  async createBooking(
    request: CreateBookingRequest,
    idempotencyKey?: string,
  ): Promise<BookingResponse> {
    const key = idempotencyKey ?? crypto.randomUUID();
    const headers = new HttpHeaders({ 'Idempotency-Key': key });
    try {
      return await firstValueFrom(
        this.http.post<BookingResponse>(this.baseUrl, { ...request, idempotencyKey: key }, { headers }),
      );
    } catch (err) {
      throw this.toApiError(err, 'Impossible de créer la réservation.');
    }
  }

  async getMyBookings(): Promise<BookingResponse[]> {
    try {
      return await firstValueFrom(this.http.get<BookingResponse[]>(`${this.baseUrl}/me`));
    } catch (err) {
      throw this.toApiError(err, 'Impossible de charger vos réservations.');
    }
  }

  async getBooking(id: string): Promise<BookingResponse> {
    try {
      return await firstValueFrom(this.http.get<BookingResponse>(`${this.baseUrl}/${id}`));
    } catch (err) {
      throw this.toApiError(err, 'Impossible de charger cette réservation.');
    }
  }

  async payBooking(id: string, scenario?: PaymentScenario): Promise<BookingResponse> {
    try {
      return await firstValueFrom(
        this.http.post<BookingResponse>(`${this.baseUrl}/${id}/pay`, scenario ? { scenario } : {}),
      );
    } catch (err) {
      if (err instanceof HttpErrorResponse && err.error && typeof err.error === 'object' && 'status' in err.error && 'id' in err.error) {
        // 402 PAYMENT_FAILED ou 409 REFUND_REQUIRED renvoient le BookingResponse à jour
        const body = err.error as BookingResponse;
        throw new BookingApiError(
          body.failureReason || this.defaultMessage(err.status),
          err.status,
          body,
        );
      }
      throw this.toApiError(err, 'Le paiement a échoué.');
    }
  }

  async cancelBooking(id: string): Promise<BookingResponse> {
    try {
      return await firstValueFrom(
        this.http.post<BookingResponse>(`${this.baseUrl}/${id}/cancel`, {}),
      );
    } catch (err) {
      throw this.toApiError(err, "Impossible d'annuler la réservation.");
    }
  }

  private toApiError(err: unknown, fallback: string): BookingApiError {
    if (err instanceof HttpErrorResponse) {
      if (isProblemDetail(err.error)) {
        return new BookingApiError(err.error.detail!, err.status);
      }
      return new BookingApiError(
        this.defaultMessage(err.status, fallback),
        err.status,
        undefined,
        isOfflineProxyError(err),
      );
    }
    return new BookingApiError(fallback, 0, undefined, true);
  }

  private defaultMessage(status: number, fallback = 'Une erreur est survenue.'): string {
    switch (status) {
      case 0:
        return 'API indisponible (Gateway non démarrée).';
      case 401:
        return 'Veuillez vous connecter pour gérer vos réservations.';
      case 403:
        return "Vous n'êtes pas autorisé à accéder à cette réservation.";
      case 404:
        return 'Réservation ou place introuvable.';
      case 409:
        return 'Conflit : cette place vient peut-être d’être prise ou le blocage a expiré.';
      case 503:
        return 'Service temporairement indisponible. Réessayez dans quelques instants.';
      default:
        return fallback;
    }
  }
}
