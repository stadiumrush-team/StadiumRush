export type SeatStatus = 'AVAILABLE' | 'LOCKED' | 'SOLD';

export interface Seat {
  id: number;
  rowLabel: string;
  seatNumber: number;
  label: string;
  status: SeatStatus;
}

export interface SeatSection {
  sectionCode: string;
  seats: Seat[];
}

export interface SeatPlan {
  matchId: number;
  sections: SeatSection[];
}

export interface Occupancy {
  matchId: number;
  available: number;
  locked: number;
  sold: number;
  bySection: Record<string, Record<SeatStatus, number>>;
}

export const SEAT_LABELS: Record<SeatStatus, string> = {
  AVAILABLE: 'libre',
  LOCKED: 'réservée pour l’instant',
  SOLD: 'vendue',
};
