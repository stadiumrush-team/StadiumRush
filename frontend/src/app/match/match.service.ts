import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { MatchPriceResponse, MatchResponse, SeatPlanResponse } from './match.models';

export class MatchApiError extends Error {
  constructor(message: string, readonly status: number, readonly offline = false) {
    super(message);
    this.name = 'MatchApiError';
  }
}

@Injectable({ providedIn: 'root' })
export class MatchService {
  private readonly http = inject(HttpClient);

  async getMatches(): Promise<MatchResponse[]> {
    try {
      return await firstValueFrom(this.http.get<MatchResponse[]>('/matches'));
    } catch (error) {
      throw this.toError(error, 'Impossible de charger les matchs.');
    }
  }

  async getPrices(matchId: number): Promise<MatchPriceResponse[]> {
    try {
      return await firstValueFrom(this.http.get<MatchPriceResponse[]>(`/matches/${matchId}/prices`));
    } catch (error) {
      throw this.toError(error, 'Tarifs indisponibles.');
    }
  }

  async getSeatPlan(matchId: number): Promise<SeatPlanResponse> {
    try {
      return await firstValueFrom(this.http.get<SeatPlanResponse>(`/seats/matches/${matchId}`));
    } catch (error) {
      throw this.toError(error, 'Plan du stade indisponible.');
    }
  }

  private toError(error: unknown, fallback: string): MatchApiError {
    if (error instanceof HttpErrorResponse) {
      const detail = (error.error as { detail?: string } | null)?.detail;
      const offline = error.status === 0 || ([500, 502, 503, 504].includes(error.status) && !detail);
      return new MatchApiError(detail || (offline ? 'API indisponible.' : fallback), error.status, offline);
    }
    return new MatchApiError(fallback, 0, true);
  }
}
