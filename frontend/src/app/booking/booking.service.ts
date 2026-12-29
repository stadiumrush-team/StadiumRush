import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Booking, BookingPage, BookingStatus, MatchSales } from './booking.models';

/** Réponses de la banque simulée. */
export type PaymentScenario = 'SUCCESS' | 'REFUSED' | 'SLOW' | 'FAILURE';

@Injectable({ providedIn: 'root' })
export class BookingService {
  private readonly http = inject(HttpClient);

  // ===== Client =====

  /** La même clé renvoie toujours la même réservation : un double clic ne bloque pas deux places. */
  create(matchId: number, seatId: number, idempotencyKey: string): Promise<Booking> {
    return firstValueFrom(this.http.post<Booking>('/bookings', { matchId, seatId }, {
      headers: { 'Idempotency-Key': idempotencyKey },
    }));
  }

  mine(): Promise<Booking[]> {
    return firstValueFrom(this.http.get<Booking[]>('/bookings/me'));
  }

  get(id: string): Promise<Booking> {
    return firstValueFrom(this.http.get<Booking>(`/bookings/${id}`));
  }

  /** Un refus (402) ou un remboursement (409) est un résultat, pas une erreur : la réservation à jour est renvoyée. */
  async pay(id: string, scenario: PaymentScenario | null): Promise<Booking> {
    try {
      return await firstValueFrom(this.http.post<Booking>(`/bookings/${id}/pay`, scenario ? { scenario } : {}));
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.error?.id === id) return error.error as Booking;
      throw error;
    }
  }

  /** Le client annule sa réservation, ou l'administrateur celle d'un client. */
  cancel(id: string): Promise<Booking> {
    return firstValueFrom(this.http.post<Booking>(`/bookings/${id}/cancel`, null));
  }

  // ===== Administrateur =====

  search(filter: { matchId: number | null; status: BookingStatus | null; page: number }): Promise<BookingPage> {
    const params: Record<string, string | number> = { page: filter.page, size: 20 };
    if (filter.matchId) params['matchId'] = filter.matchId;
    if (filter.status) params['status'] = filter.status;
    return firstValueFrom(this.http.get<BookingPage>('/bookings/admin', { params }));
  }

  sales(): Promise<MatchSales[]> {
    return firstValueFrom(this.http.get<MatchSales[]>('/bookings/admin/sales'));
  }
}
