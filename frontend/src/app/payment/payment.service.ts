import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { PaymentScenario } from '../booking/booking.service';
import { hasStatus } from '../shared/api-error';
import { AdminPayment, Payment, PaymentStatus, Refund } from './payment.models';

@Injectable({ providedIn: 'root' })
export class PaymentService {
  private readonly http = inject(HttpClient);

  /** Le paiement d'une réservation, ou null si aucun n'a été tenté. */
  async forBooking(bookingId: string): Promise<Payment | null> {
    try {
      return await firstValueFrom(this.http.get<Payment>(`/payments/reservation/${bookingId}`));
    } catch (error) {
      if (hasStatus(error, 404)) return null;
      throw error;
    }
  }

  // ===== Administrateur =====

  listForAdmin(statuses: PaymentStatus[] = []): Promise<AdminPayment[]> {
    const params = statuses.length ? { status: statuses.join(',') } : undefined;
    return firstValueFrom(this.http.get<AdminPayment[]>('/payments/admin', { params }));
  }

  refunds(): Promise<Refund[]> {
    return firstValueFrom(this.http.get<Refund[]>('/payments/admin/refunds'));
  }

  async defaultScenario(): Promise<PaymentScenario> {
    return (await firstValueFrom(this.http.get<{ scenario: PaymentScenario }>('/payments/admin/scenario'))).scenario;
  }

  async setDefaultScenario(scenario: PaymentScenario): Promise<void> {
    await firstValueFrom(this.http.put('/payments/admin/scenario', { scenario }));
  }
}
