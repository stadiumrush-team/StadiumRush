import { StatusLabel } from '../shared/status-label.component';

export type DeliveryStatus = 'PENDING' | 'SENT' | 'FAILED';

/** L'e-mail de confirmation d'un billet. */
export interface Delivery {
  ticketNumber: string;
  userId: string;
  status: DeliveryStatus;
  attempts: number;
  sentAt: string | null;
  nextAttemptAt: string | null;
  lastError: string | null;
}

export interface DeliveryAttempt {
  attemptedAt: string;
  error: string | null;
}

export const DELIVERY_LABELS: Record<DeliveryStatus, StatusLabel> = {
  PENDING: { text: 'En attente', tone: 'wait' },
  SENT: { text: 'Envoyé', tone: 'ok' },
  FAILED: { text: 'En échec', tone: 'bad' },
};

/** Codes d'erreur enregistrés par notification-service. */
export function deliveryError(code: string | null): string {
  if (!code) return '';
  if (code === 'NO_VERIFIED_EMAIL') return 'Le client n’a pas confirmé son adresse e-mail';
  if (code.startsWith('Mail')) return 'Le serveur d’e-mails ne répond pas';
  if (/Http|Rest|ResourceAccess/.test(code)) return 'Keycloak ne répond pas ou refuse la demande';
  return `Erreur technique (${code})`;
}
