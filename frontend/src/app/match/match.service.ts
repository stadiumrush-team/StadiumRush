import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AdminMatch, Match, MatchForm, SalesReport, SectionPrice, Stadium, StadiumSection } from './match.models';

@Injectable({ providedIn: 'root' })
export class MatchService {
  private readonly http = inject(HttpClient);

  // ===== Client =====

  list(): Promise<Match[]> {
    return firstValueFrom(this.http.get<Match[]>('/matches'));
  }

  get(id: number): Promise<Match> {
    return firstValueFrom(this.http.get<Match>(`/matches/${id}`));
  }

  prices(id: number): Promise<SectionPrice[]> {
    return firstValueFrom(this.http.get<SectionPrice[]>(`/matches/${id}/prices`));
  }

  // ===== Administrateur =====

  listForAdmin(): Promise<AdminMatch[]> {
    return firstValueFrom(this.http.get<AdminMatch[]>('/matches/admin'));
  }

  getForAdmin(id: number): Promise<AdminMatch> {
    return firstValueFrom(this.http.get<AdminMatch>(`/matches/admin/${id}`));
  }

  create(form: MatchForm, stadiumId: number): Promise<Match> {
    return firstValueFrom(this.http.post<Match>('/matches', { ...form, stadiumId }));
  }

  update(id: number, form: MatchForm): Promise<Match> {
    return firstValueFrom(this.http.put<Match>(`/matches/${id}`, form));
  }

  setPrice(id: number, sectionId: number, price: number, currency = 'MAD'): Promise<SectionPrice> {
    return firstValueFrom(this.http.put<SectionPrice>(`/matches/${id}/prices`, { sectionId, price, currency }));
  }

  setSalesPeriod(id: number, openAt: string, closeAt: string): Promise<Match> {
    return firstValueFrom(this.http.put<Match>(`/matches/${id}/sales-period`, { openAt, closeAt }));
  }

  openSales(id: number): Promise<Match> {
    return firstValueFrom(this.http.post<Match>(`/matches/${id}/open-sales`, null));
  }

  closeSales(id: number): Promise<Match> {
    return firstValueFrom(this.http.post<Match>(`/matches/${id}/close-sales`, null));
  }

  /** Lance le traitement Spring Batch, qui calcule un rapport par match publié. Renvoie « Job COMPLETED ». */
  runSalesReports(): Promise<string> {
    return firstValueFrom(this.http.post('/matches/sales-reports/run', null, { responseType: 'text' }));
  }

  salesReports(id: number): Promise<SalesReport[]> {
    return firstValueFrom(this.http.get<SalesReport[]>(`/matches/${id}/sales-reports`));
  }

  stadiums(): Promise<Stadium[]> {
    return firstValueFrom(this.http.get<Stadium[]>('/stadiums'));
  }

  createStadium(stadium: { name: string; city: string; sections: StadiumSection[] }): Promise<Stadium> {
    return firstValueFrom(this.http.post<Stadium>('/stadiums', stadium));
  }
}
