import { provideHttpClient } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { BookingListComponent } from './app/booking/booking-list.component';
import { BookingPanelComponent } from './app/booking/booking-panel.component';
import { BookingResponse } from './app/booking/booking.models';
import { BookingApiError, BookingService } from './app/booking/booking.service';
import { MatchApiError, MatchService } from './app/match/match.service';
import { MatchCard, SelectableSeat } from './app/match/match.models';
import { TicketListComponent } from './app/ticket/ticket-list.component';
import { TicketStewardComponent } from './app/ticket/ticket-steward.component';
import { TicketResponse } from './app/ticket/ticket.models';
import { TicketService } from './app/ticket/ticket.service';

type AppView = 'matches' | 'bookings' | 'tickets' | 'steward' | 'admin';

@Component({
  selector: 'app-root',
  imports: [BookingPanelComponent, BookingListComponent, TicketListComponent, TicketStewardComponent],
  templateUrl: './matches.html',
})
class StadiumRushApp implements OnInit {
  private readonly bookingService = inject(BookingService);
  private readonly ticketService = inject(TicketService);
  private readonly matchService = inject(MatchService);
  private seatRequestId = 0;

  readonly matches = signal<MatchCard[]>([]);
  readonly matchesLoading = signal(true);
  readonly matchError = signal<string | null>(null);
  readonly demoMatches = signal(false);
  readonly seatLoading = signal(false);
  readonly seatError = signal<string | null>(null);
  readonly seats = signal<SelectableSeat[]>([]);
  readonly seatSections = signal<string[]>([]);
  readonly activeSection = signal('');
  readonly selectedMatch = signal<number | null>(null);
  readonly view = signal<AppView>('matches');
  readonly closedMatches = signal<number[]>([]);
  readonly selectedSeat = signal<SelectableSeat | null>(null);
  readonly checkoutMatch = signal<MatchCard | null>(null);
  readonly activeBooking = signal<BookingResponse | null>(null);
  readonly sessionBookings = signal<BookingResponse[]>([]);
  readonly sessionTickets = signal<TicketResponse[]>([]);
  readonly mobileNavOpen = signal(false);
  readonly skeletonCards = [1, 2, 3];
  private readonly euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });

  ngOnInit(): void {
    void this.loadMatches();
  }

  async loadMatches(): Promise<void> {
    this.matchesLoading.set(true);
    this.matchError.set(null);
    try {
      const records = await this.matchService.getMatches();
      const cards = await Promise.all(records.map(async match => {
        let price: number | null = null;
        let currency = 'EUR';
        try {
          const prices = await this.matchService.getPrices(match.id);
          const lowest = prices.reduce((min, item) => item.price < min.price ? item : min, prices[0]);
          price = lowest?.price ?? null;
          currency = lowest?.currency || currency;
        } catch {
          // Match information remains useful when only the optional prices route is offline.
        }
        return {
          id: match.id,
          homeTeam: match.homeTeam,
          awayTeam: match.awayTeam,
          kickoff: match.kickoff,
          stadium: match.stadiumName,
          city: match.city,
          status: match.status,
          price,
          currency,
        } satisfies MatchCard;
      }));
      this.matches.set(cards);
      this.demoMatches.set(false);
      if (cards.length === 0) this.matchError.set('Aucun match n’est actuellement disponible. Revenez bientôt pour découvrir les prochaines affiches.');
    } catch (error) {
      if (error instanceof MatchApiError && error.offline) {
        this.matches.set([
          { id: 1, homeTeam: 'Paris SG', awayTeam: 'Marseille', kickoff: '2027-01-16T20:45:00', stadium: 'Parc des Princes', city: 'Paris', status: 'SALES_OPEN', price: 35, currency: 'EUR', demo: true },
          { id: 2, homeTeam: 'Lyon', awayTeam: 'Lille', kickoff: '2027-01-17T18:00:00', stadium: 'Groupama Stadium', city: 'Décines', status: 'SALES_OPEN', price: 25, currency: 'EUR', demo: true },
        ]);
        this.demoMatches.set(true);
      } else {
        this.matchError.set(error instanceof Error ? error.message : 'Impossible de charger les matchs.');
      }
    } finally {
      this.matchesLoading.set(false);
    }
  }

  async toggleSeats(match: MatchCard): Promise<void> {
    if (this.selectedMatch() === match.id) {
      this.seatRequestId++;
      this.seatLoading.set(false);
      this.selectedMatch.set(null);
      this.selectedSeat.set(null);
      return;
    }
    this.selectedMatch.set(match.id);
    const requestId = ++this.seatRequestId;
    this.selectedSeat.set(null);
    this.seatError.set(null);
    this.seats.set([]);
    this.seatSections.set([]);
    this.activeSection.set('');
    this.seatLoading.set(true);
    try {
      const plan = await this.matchService.getSeatPlan(match.id);
      if (requestId !== this.seatRequestId) return;
      this.seats.set(plan.sections.flatMap(section => section.seats.map(seat => ({
        id: seat.id,
        label: seat.label,
        sectionCode: section.sectionCode,
        status: seat.status,
        available: seat.status === 'AVAILABLE',
      }))));
      this.setSeatSections(plan.sections.map(section => section.sectionCode));
      if (!this.seats().length) this.seatError.set('Le plan de ce stade n’est pas encore disponible.');
    } catch (error) {
      if (requestId !== this.seatRequestId) return;
      if (error instanceof MatchApiError && error.offline && match.demo) {
        this.seats.set([
          { id: 101, label: 'A · Rang 04 · Place 12', sectionCode: 'A', status: 'AVAILABLE', available: true },
          { id: 102, label: 'A · Rang 04 · Place 13', sectionCode: 'A', status: 'LOCKED', available: false },
          { id: 103, label: 'A · Rang 04 · Place 14', sectionCode: 'A', status: 'SOLD', available: false },
          { id: 104, label: 'A · Rang 04 · Place 15', sectionCode: 'A', status: 'AVAILABLE', available: true },
          { id: 105, label: 'B · Rang 07 · Place 08', sectionCode: 'B', status: 'AVAILABLE', available: true },
          { id: 106, label: 'B · Rang 07 · Place 09', sectionCode: 'B', status: 'AVAILABLE', available: true },
        ]);
        this.setSeatSections(['A', 'B']);
        this.seatError.set('Plan de démonstration : le service des places est hors ligne.');
      } else {
        this.seatError.set(error instanceof Error ? error.message : 'Impossible de charger les places.');
      }
    } finally {
      if (requestId === this.seatRequestId) this.seatLoading.set(false);
    }
  }

  private setSeatSections(sections: string[]): void {
    const unique = [...new Set(sections)];
    this.seatSections.set(unique);
    this.activeSection.set(unique[0] ?? '');
  }

  seatsForActiveSection(): SelectableSeat[] {
    return this.seats().filter(seat => seat.sectionCode === this.activeSection());
  }

  startCheckout(match: MatchCard): void {
    if (!this.selectedSeat()) return;
    this.activeBooking.set(null);
    this.checkoutMatch.set(match);
  }

  onBookingUpdated(updated: BookingResponse): void {
    this.sessionBookings.update(list => {
      const exists = list.some(item => item.id === updated.id);
      return exists ? list.map(item => item.id === updated.id ? updated : item) : [updated, ...list];
    });
  }

  onBookingConfirmed(confirmed: BookingResponse): void {
    void this.issueTicketForBooking(confirmed);
  }

  private async issueTicketForBooking(confirmed: BookingResponse): Promise<void> {
    if (this.sessionTickets().some(ticket => ticket.reservationId === confirmed.id)) return;
    const match = this.matches().find(item => item.id === confirmed.matchId);
    try {
      const issued = await this.ticketService.issueTicket({
        reservationId: confirmed.id,
        matchId: confirmed.matchId,
        seatId: confirmed.seatId,
        userId: confirmed.customerId || 'demo-client',
        sectionCode: confirmed.sectionCode || 'A',
        seatLabel: confirmed.seatLabel || `Place ${confirmed.seatId}`,
        homeTeam: match?.homeTeam,
        awayTeam: match?.awayTeam,
        stadiumName: match?.stadium,
        price: confirmed.amount,
        currency: confirmed.currency || 'EUR',
      });
      this.upsertTicket(issued);
    } catch {
      const shortCode = 'SR-' + confirmed.id.slice(0, 8).toUpperCase();
      this.upsertTicket({
        id: confirmed.id,
        ticketCode: shortCode,
        reservationId: confirmed.id,
        matchId: confirmed.matchId,
        seatId: confirmed.seatId,
        userId: confirmed.customerId || 'demo-client',
        sectionCode: confirmed.sectionCode || 'A',
        rowLabel: null,
        number: null,
        seatLabel: confirmed.seatLabel || `Place ${confirmed.seatId}`,
        qrCode: `SR:${shortCode}:${confirmed.id}`,
        status: 'VALID',
        issuedAt: new Date().toISOString(),
        validatedAt: null,
        homeTeam: match?.homeTeam || null,
        awayTeam: match?.awayTeam || null,
        matchLabel: match ? `${match.homeTeam} – ${match.awayTeam}` : `Match #${confirmed.matchId}`,
        stadiumName: match?.stadium || null,
        kickoff: match?.kickoff || null,
        price: confirmed.amount,
        currency: confirmed.currency || 'EUR',
      });
    }
  }

  upsertTicket(ticket: TicketResponse): void {
    this.sessionTickets.update(list => [ticket, ...list.filter(item => item.reservationId !== ticket.reservationId)]);
  }

  onTicketsLoaded(tickets: TicketResponse[]): void {
    for (const ticket of tickets) this.upsertTicket(ticket);
  }

  resumeBooking(booking: BookingResponse): void {
    const match = this.matches().find(item => item.id === booking.matchId) ?? {
      id: booking.matchId,
      homeTeam: `Match #${booking.matchId}`,
      awayTeam: '',
      kickoff: '',
      stadium: 'StadiumRush',
      city: '',
      status: 'SALES_OPEN',
      price: booking.amount,
      currency: booking.currency || 'EUR',
    };
    this.selectedSeat.set({ id: booking.seatId, label: booking.seatLabel || `Place ${booking.seatId}`, sectionCode: booking.sectionCode, status: 'LOCKED', available: false });
    this.activeBooking.set(booking);
    this.checkoutMatch.set(match);
    this.view.set('matches');
  }

  async cancelFromList(booking: BookingResponse): Promise<void> {
    try {
      const cancelled = await this.bookingService.cancelBooking(booking.id);
      this.onBookingUpdated(cancelled);
      this.resumeBooking(cancelled);
    } catch (error) {
      if (error instanceof BookingApiError && error.isOffline) {
        this.onBookingUpdated({ ...booking, status: 'CANCELLED', failureReason: 'Annulée par le client', remainingSeconds: 0, updatedAt: new Date().toISOString() });
      }
      this.resumeBooking(booking);
    }
  }

  returnFromCheckout(): void {
    if (this.activeBooking()?.status === 'CONFIRMED') {
      this.selectedMatch.set(null);
      this.selectedSeat.set(null);
    }
    this.activeBooking.set(null);
    this.checkoutMatch.set(null);
  }

  showView(next: AppView): void {
    this.view.set(next);
    this.checkoutMatch.set(null);
    this.mobileNavOpen.set(false);
  }

  scrollToFixtures(): void {
    document.getElementById('fixtures')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  showBookings(): void { this.showView('bookings'); }
  showTickets(): void { this.showView('tickets'); }
  showSteward(): void { this.showView('steward'); }

  formatPrice(amount: number | null | undefined, currency = 'EUR'): string {
    if (amount == null) return 'Tarif à venir';
    return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: currency || 'EUR' }).format(amount);
  }

  formatKickoff(value: string): string {
    if (!value) return 'Date à confirmer';
    return new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' }).format(new Date(value));
  }

  matchSalesOpen(match: MatchCard): boolean {
    return match.status === 'SALES_OPEN' || !!match.demo;
  }

  addMatch(event: Event, teams: string, date: string, stadium: string, price: string): void {
    event.preventDefault();
    const [homeTeam, ...away] = teams.split(/\s+[–-]\s+/);
    const start = new Date(date);
    const amount = Number(price);
    if (!homeTeam?.trim() || !away.join('').trim() || !stadium.trim() || !Number.isFinite(start.getTime()) || !Number.isFinite(amount) || amount <= 0) return;
    this.matches.update(list => [...list, { id: Date.now(), homeTeam: homeTeam.trim(), awayTeam: away.join('–').trim(), kickoff: start.toISOString(), stadium: stadium.trim(), city: '', status: 'SALES_OPEN', price: amount, currency: 'EUR', demo: true }]);
    (event.currentTarget as HTMLFormElement).reset();
  }

  salesFor(matchId: number): { count: number; revenue: number } {
    const tickets = this.sessionTickets().filter(ticket => ticket.matchId === matchId);
    return { count: tickets.length, revenue: tickets.reduce((sum, ticket) => sum + (ticket.price ?? 0), 0) };
  }
}

bootstrapApplication(StadiumRushApp, { providers: [provideHttpClient()] }).catch(console.error);
