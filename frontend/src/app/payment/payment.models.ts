import { PaymentScenario } from '../booking/booking.service';
import { StatusLabel } from '../shared/status-label.component';

export type PaymentStatus = 'PENDING' | 'TO_VERIFY' | 'SUCCEEDED' | 'REFUSED' | 'UNAVAILABLE' | 'REFUNDED';

export interface Payment {
  id: string;
  reservationId: string;
  matchId: number;
  seatId: number;
  customerId: string;
  amount: number;
  currency: string;
  status: PaymentStatus;
  reference: string;
  message: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PaymentAttempt {
  attemptedAt: string;
  result: PaymentStatus;
  durationMs: number | null;
}

export interface AdminPayment {
  payment: Payment;
  scenario: PaymentScenario;
  attempts: PaymentAttempt[];
}

export interface Refund {
  id: string;
  reservationId: string;
  paymentReference: string;
  amount: number;
  currency: string;
  reason: string;
  refundedAt: string;
}

export const PAYMENT_LABELS: Record<PaymentStatus, StatusLabel> = {
  PENDING: { text: 'En cours', tone: 'wait' },
  TO_VERIFY: { text: 'À vérifier', tone: 'wait' },
  SUCCEEDED: { text: 'Accepté', tone: 'ok' },
  REFUSED: { text: 'Refusé', tone: 'bad' },
  UNAVAILABLE: { text: 'Banque en panne', tone: 'bad' },
  REFUNDED: { text: 'Remboursé', tone: 'off' },
};
