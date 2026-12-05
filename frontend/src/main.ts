import { Component, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';

interface Match {
  id: number;
  teams: string;
  date: string;
  stadium: string;
  price: number;
}

interface DemoTicket {
  number: string;
  match: Match;
  seat: string;
}

@Component({
  selector: 'app-root',
  templateUrl: './matches.html',
})
class MatchList {
  readonly matches = signal<Match[]>([
    { id: 1, teams: 'Paris SG – Marseille', date: 'Samedi 16 janvier · 20 h 45', stadium: 'Parc des Princes', price: 35 },
    { id: 2, teams: 'Lyon – Lille', date: 'Dimanche 17 janvier · 18 h', stadium: 'Groupama Stadium', price: 25 },
  ]);

  readonly selectedMatch = signal<number | null>(null);
  readonly view = signal<'matches' | 'tickets' | 'admin'>('matches');
  readonly closedMatches = signal<number[]>([]);
  readonly selectedSeat = signal<string | null>(null);
  readonly checkoutMatch = signal<Match | null>(null);
  readonly paymentResult = signal<'success' | 'refused' | null>(null);
  readonly ticketNumber = signal<string | null>(null);
  readonly demoTickets = signal<DemoTicket[]>([]);
  private readonly euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });
  readonly seats = [
    { number: 'A12', status: 'Disponible', available: true },
    { number: 'A13', status: 'Réservée', available: false },
    { number: 'A14', status: 'Vendue', available: false },
    { number: 'A15', status: 'Disponible', available: true },
  ];

  toggleSeats(matchId: number): void {
    this.selectedMatch.set(this.selectedMatch() === matchId ? null : matchId);
    this.selectedSeat.set(null);
  }

  toggleSales(matchId: number): void {
    if (this.closedMatches().includes(matchId)) {
      this.closedMatches.update(ids => ids.filter(id => id !== matchId));
      return;
    }

    this.closedMatches.update(ids => [...ids, matchId]);
    if (this.selectedMatch() === matchId) {
      this.returnFromCheckout();
      this.selectedMatch.set(null);
      this.selectedSeat.set(null);
    }
  }

  addMatch(event: Event, teams: string, date: string, stadium: string, price: string): void {
    event.preventDefault();
    const start = new Date(date);
    const amount = Number(price);
    if (!teams.trim() || !stadium.trim() || !Number.isFinite(start.getTime()) || !Number.isFinite(amount) || amount <= 0) {
      return;
    }

    this.matches.update(matches => [...matches, {
      id: matches.length + 1,
      teams: teams.trim(),
      date: new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeStyle: 'short' }).format(start),
      stadium: stadium.trim(),
      price: amount,
    }]);
    (event.currentTarget as HTMLFormElement).reset();
  }

  returnFromCheckout(): void {
    if (this.paymentResult() === 'success') {
      this.selectedMatch.set(null);
      this.selectedSeat.set(null);
    }
    this.paymentResult.set(null);
    this.ticketNumber.set(null);
    this.checkoutMatch.set(null);
  }

  showTickets(): void {
    if (this.paymentResult() === 'success') this.returnFromCheckout();
    this.view.set('tickets');
  }

  acceptPayment(): void {
    const match = this.checkoutMatch();
    const seat = this.selectedSeat();
    if (!match || !seat || this.paymentResult() === 'success') return;

    const number = crypto.randomUUID();
    this.demoTickets.update(tickets => [...tickets, { number, match, seat }]);
    this.ticketNumber.set(number);
    this.paymentResult.set('success');
  }

  formatPrice(amount: number): string {
    return this.euros.format(amount);
  }

  salesFor(matchId: number): { count: number; revenue: number } {
    const tickets = this.demoTickets().filter(ticket => ticket.match.id === matchId);
    return {
      count: tickets.length,
      revenue: tickets.reduce((sum, ticket) => sum + ticket.match.price, 0),
    };
  }
}

bootstrapApplication(MatchList).catch(console.error);
