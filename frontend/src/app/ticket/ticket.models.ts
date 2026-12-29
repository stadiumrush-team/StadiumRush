import { StatusLabel } from '../shared/status-label.component';

export type TicketStatus = 'VALID' | 'USED' | 'CANCELLED';

export interface Ticket {
  id: string;
  ticketCode: string;
  reservationId: string;
  matchId: number;
  userId: string;
  sectionCode: string;
  seatLabel: string;
  /** Texte contenu dans le QR code, lu à l'entrée du stade. */
  qrCode: string;
  status: TicketStatus;
  issuedAt: string;
  validatedAt: string | null;
  homeTeam: string | null;
  awayTeam: string | null;
  matchLabel: string;
  stadiumName: string | null;
  kickoff: string | null;
  price: number | null;
  currency: string | null;
}

export const TICKET_LABELS: Record<TicketStatus, StatusLabel> = {
  VALID: { text: 'Valide', tone: 'ok' },
  USED: { text: 'Déjà utilisé', tone: 'off' },
  CANCELLED: { text: 'Annulé', tone: 'bad' },
};
