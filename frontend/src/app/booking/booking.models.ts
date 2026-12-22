export type BookingStatus =
  | 'PENDING_PAYMENT'
  | 'CONFIRMED'
  | 'PAYMENT_FAILED'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'REFUND_REQUIRED';

export type PaymentScenario = 'SUCCESS' | 'REFUSED' | 'SLOW' | 'FAILURE';

export interface CreateBookingRequest {
  matchId: number;
  seatId: number;
  idempotencyKey?: string;
}

export interface PayBookingRequest {
  scenario?: PaymentScenario;
}

export interface BookingResponse {
  id: string;
  matchId: number;
  seatId: number;
  seatLabel: string;
  sectionCode: string;
  customerId: string;
  amount: number;
  currency: string;
  status: BookingStatus;
  lockExpiresAt: string | null;
  remainingSeconds: number;
  serverTime: string;
  paymentReference: string | null;
  failureReason: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
}

export const BOOKING_STATUS_META: Record<
  BookingStatus,
  { label: string; badgeClass: string; alertClass: string }
> = {
  PENDING_PAYMENT: {
    label: 'En attente de paiement',
    badgeClass: 'text-bg-warning',
    alertClass: 'alert-warning',
  },
  CONFIRMED: {
    label: 'Confirmée',
    badgeClass: 'text-bg-success',
    alertClass: 'alert-success',
  },
  PAYMENT_FAILED: {
    label: 'Paiement refusé',
    badgeClass: 'text-bg-danger',
    alertClass: 'alert-danger',
  },
  EXPIRED: {
    label: 'Expirée',
    badgeClass: 'text-bg-secondary',
    alertClass: 'alert-secondary',
  },
  CANCELLED: {
    label: 'Annulée',
    badgeClass: 'text-bg-secondary',
    alertClass: 'alert-secondary',
  },
  REFUND_REQUIRED: {
    label: 'Remboursement requis',
    badgeClass: 'text-bg-info',
    alertClass: 'alert-info',
  },
};

export function formatCountdown(seconds: number): string {
  const safe = Math.max(0, Math.floor(seconds));
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}
