import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { IssueTicketRequest, TicketResponse } from './ticket.models';

export class TicketApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly isOffline = false,
  ) {
    super(message);
    this.name = 'TicketApiError';
  }
}

interface ProblemDetailLike {
  detail?: string;
}

function isOfflineProxyError(err: HttpErrorResponse): boolean {
  if (err.status === 0) return true;
  const detail = (err.error as ProblemDetailLike | null)?.detail;
  if (typeof detail === 'string') return false;
  return err.status === 500 || err.status === 502 || err.status === 503 || err.status === 504;
}

@Injectable({ providedIn: 'root' })
export class TicketService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/tickets';
  private readonly devHeaders = new HttpHeaders({ 'X-User-Id': 'demo-client' });

  async getMyTickets(): Promise<TicketResponse[]> {
    try {
      return await firstValueFrom(
        this.http.get<TicketResponse[]>(`${this.baseUrl}/me`, { headers: this.devHeaders }),
      );
    } catch (err) {
      throw this.toApiError(err, 'Impossible de charger vos billets.');
    }
  }

  async getByReservation(reservationId: string): Promise<TicketResponse> {
    try {
      return await firstValueFrom(
        this.http.get<TicketResponse>(`${this.baseUrl}/reservation/${reservationId}`, {
          headers: this.devHeaders,
        }),
      );
    } catch (err) {
      throw this.toApiError(err, 'Billet introuvable pour cette réservation.');
    }
  }

  async issueTicket(request: IssueTicketRequest): Promise<TicketResponse> {
    try {
      return await firstValueFrom(
        this.http.post<TicketResponse>(
          this.baseUrl,
          { userId: 'demo-client', ...request },
          { headers: this.devHeaders },
        ),
      );
    } catch (err) {
      throw this.toApiError(err, "Impossible d'émettre le billet.");
    }
  }

  async validateTicket(code: string): Promise<TicketResponse> {
    try {
      return await firstValueFrom(
        this.http.post<TicketResponse>(
          `${this.baseUrl}/validate`,
          { code },
          { headers: this.devHeaders },
        ),
      );
    } catch (err) {
      throw this.toApiError(err, 'Validation du billet refusée.');
    }
  }

  private toApiError(err: unknown, fallback: string): TicketApiError {
    if (err instanceof HttpErrorResponse) {
      if (isOfflineProxyError(err)) {
        return new TicketApiError('Ticket Service injoignable.', err.status, true);
      }
      const detail = (err.error as ProblemDetailLike | null)?.detail;
      return new TicketApiError(detail || fallback, err.status, false);
    }
    return new TicketApiError(fallback, 0, false);
  }
}
