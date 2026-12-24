export type MatchStatus = 'DRAFT' | 'PUBLISHED' | 'SALES_OPEN' | 'SALES_CLOSED' | 'COMPLETED' | string;

export interface MatchResponse {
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

export interface MatchPriceResponse {
  sectionCode: string;
  category: string;
  price: number;
  currency: string;
}

export type SeatStatus = 'AVAILABLE' | 'LOCKED' | 'SOLD' | string;

export interface SeatResponse {
  id: number;
  rowLabel: string;
  seatNumber: number;
  label: string;
  status: SeatStatus;
}

export interface SeatSectionResponse {
  sectionCode: string;
  seats: SeatResponse[];
}

export interface SeatPlanResponse {
  matchId: number;
  sections: SeatSectionResponse[];
}

export interface MatchCard {
  id: number;
  homeTeam: string;
  awayTeam: string;
  kickoff: string;
  stadium: string;
  city: string;
  status: string;
  price: number | null;
  currency: string;
  demo?: boolean;
}

export interface SelectableSeat {
  id: number;
  label: string;
  sectionCode: string;
  status: string;
  available: boolean;
}
