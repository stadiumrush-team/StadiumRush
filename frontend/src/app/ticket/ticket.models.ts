export type TicketStatus = 'VALID' | 'USED' | 'CANCELLED';

export interface IssueTicketRequest {
  reservationId: string;
  matchId: number;
  seatId?: number;
  userId?: string;
  sectionCode?: string;
  rowLabel?: string;
  number?: number;
  seatLabel?: string;
  homeTeam?: string;
  awayTeam?: string;
  stadiumName?: string;
  kickoff?: string | null;
  price?: number | null;
  currency?: string | null;
}

export interface TicketResponse {
  id: string;
  ticketCode: string;
  reservationId: string;
  matchId: number;
  seatId: number | null;
  userId: string;
  sectionCode: string;
  rowLabel: string | null;
  number: number | null;
  seatLabel: string;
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

export const TICKET_STATUS_META: Record<
  TicketStatus,
  { label: string; badgeClass: string }
> = {
  VALID: { label: 'Valide', badgeClass: 'text-bg-success' },
  USED: { label: 'Utilisé', badgeClass: 'text-bg-secondary' },
  CANCELLED: { label: 'Annulé', badgeClass: 'text-bg-danger' },
};
