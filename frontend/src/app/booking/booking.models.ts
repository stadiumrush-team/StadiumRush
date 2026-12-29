import { StatusLabel } from '../shared/status-label.component';

export type BookingStatus =
  | 'PENDING_PAYMENT'
  | 'CONFIRMED'
  | 'PAYMENT_FAILED'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'REFUND_REQUIRED';

export interface Booking {
  id: string;
  matchId: number;
  seatId: number;
  seatLabel: string;
  sectionCode: string;
  customerId: string;
  amount: number;
  currency: string;
  status: BookingStatus;
  /** Temps restant calculé par le serveur : l'horloge du navigateur n'intervient pas. */
  remainingSeconds: number;
  paymentReference: string | null;
  failureReason: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface BookingPage {
  items: Booking[];
  total: number;
  page: number;
  pages: number;
}

export interface MatchSales {
  matchId: number;
  revenue: number;
  counts: Partial<Record<BookingStatus, number>>;
}

export const BOOKING_LABELS: Record<BookingStatus, StatusLabel> = {
  PENDING_PAYMENT: { text: 'À payer', tone: 'wait' },
  CONFIRMED: { text: 'Confirmée', tone: 'ok' },
  PAYMENT_FAILED: { text: 'Paiement refusé', tone: 'bad' },
  EXPIRED: { text: 'Expirée', tone: 'off' },
  CANCELLED: { text: 'Annulée', tone: 'off' },
  REFUND_REQUIRED: { text: 'Remboursée', tone: 'bad' },
};
