import { StatusLabel } from '../shared/status-label.component';

export type MatchStatus = 'DRAFT' | 'SALES_OPEN' | 'SALES_CLOSED' | 'FINISHED';

/** Les dates sans fuseau (kickoff, salesOpenAt...) sont en heure locale du stade. */
export interface Match {
  id: number;
  homeTeam: string;
  awayTeam: string;
  kickoff: string;
  stadiumName: string;
  city: string;
  status: MatchStatus;
  salesOpenAt: string | null;
  salesCloseAt: string | null;
}

export interface SectionPrice {
  sectionCode: string;
  category: string;
  price: number;
  currency: string;
}

/** Une section du stade et son tarif pour le match, vide tant que l'administrateur ne l'a pas fixé. */
export interface AdminSection {
  sectionId: number;
  code: string;
  category: string;
  rowCount: number;
  seatsPerRow: number;
  price: number | null;
  currency: string | null;
}

export interface AdminMatch {
  match: Match;
  stadiumId: number;
  seatsPrepared: boolean;
  sections: AdminSection[];
}

export interface MatchForm {
  homeTeam: string;
  awayTeam: string;
  kickoff: string;
}

export interface SalesReport {
  id: number;
  matchId: number;
  generatedAt: string;
  periodStart: string | null;
  periodEnd: string;
  soldCount: number;
  confirmedRevenue: number;
  pendingPayments: number;
  cancelledPayments: number;
}

export interface StadiumSection {
  id?: number;
  code: string;
  category: string;
  rowCount: number;
  seatsPerRow: number;
}

export interface Stadium {
  id: number;
  name: string;
  city: string;
  capacity: number;
  sections: StadiumSection[];
}

/** draft : pas encore publié. soon : ventes programmées. open : on peut réserver. closed : ventes terminées. */
export type SaleState = 'draft' | 'soon' | 'open' | 'closed';

export function saleState(match: Match, now = new Date()): SaleState {
  if (match.status === 'DRAFT') return 'draft';
  if (match.status !== 'SALES_OPEN' || !match.salesOpenAt || !match.salesCloseAt) return 'closed';
  if (now < new Date(match.salesOpenAt)) return 'soon';
  return now < new Date(match.salesCloseAt) ? 'open' : 'closed';
}

export const SALE_LABELS: Record<SaleState, StatusLabel> = {
  draft: { text: 'Brouillon', tone: 'off' },
  soon: { text: 'Ventes programmées', tone: 'wait' },
  open: { text: 'En vente', tone: 'ok' },
  closed: { text: 'Ventes fermées', tone: 'off' },
};

export function matchName(match: Pick<Match, 'homeTeam' | 'awayTeam'>): string {
  return `${match.homeTeam} – ${match.awayTeam}`;
}
