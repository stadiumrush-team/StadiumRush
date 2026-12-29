import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AdminSection } from '../match/match.models';
import { Occupancy, SeatPlan } from './seat.models';

@Injectable({ providedIn: 'root' })
export class SeatService {
  private readonly http = inject(HttpClient);

  plan(matchId: number): Promise<SeatPlan> {
    return firstValueFrom(this.http.get<SeatPlan>(`/seats/matches/${matchId}`));
  }

  // ===== Administrateur =====

  occupancy(matchId: number): Promise<Occupancy> {
    return firstValueFrom(this.http.get<Occupancy>(`/seats/matches/${matchId}/occupancy`));
  }

  /** Les places sont créées automatiquement par Kafka. À utiliser si le message n'est pas arrivé. */
  prepare(matchId: number, sections: AdminSection[]): Promise<unknown> {
    const layout = sections.map(({ code, rowCount, seatsPerRow }) => ({ code, rowCount, seatsPerRow }));
    return firstValueFrom(this.http.post(`/seats/matches/${matchId}/prepare`, { sections: layout }));
  }
}
