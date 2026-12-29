import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { hasStatus } from '../shared/api-error';
import { Ticket } from './ticket.models';

@Injectable({ providedIn: 'root' })
export class TicketService {
  private readonly http = inject(HttpClient);

  mine(): Promise<Ticket[]> {
    return firstValueFrom(this.http.get<Ticket[]>('/tickets/me'));
  }

  /** Le billet d'une réservation, ou null s'il n'est pas encore émis. */
  async forBooking(bookingId: string): Promise<Ticket | null> {
    try {
      return await firstValueFrom(this.http.get<Ticket>(`/tickets/reservation/${bookingId}`));
    } catch (error) {
      if (hasStatus(error, 404)) return null;
      throw error;
    }
  }

  /** Le billet est émis automatiquement par Kafka. Cette demande sert de secours : jamais deux billets par réservation. */
  issue(bookingId: string): Promise<Ticket> {
    return firstValueFrom(this.http.post<Ticket>('/tickets', { reservationId: bookingId }));
  }

  // ===== Administrateur =====

  forMatch(matchId: number): Promise<Ticket[]> {
    return firstValueFrom(this.http.get<Ticket[]>(`/tickets/match/${matchId}`));
  }

  /** Contrôle à l'entrée. Refusé (409) pour un billet déjà utilisé ou valable pour un autre match. */
  validate(code: string, matchId: number): Promise<Ticket> {
    return firstValueFrom(this.http.post<Ticket>('/tickets/validate', { code, matchId }));
  }
}
