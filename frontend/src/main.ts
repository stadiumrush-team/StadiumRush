import { Component, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';

interface Match {
  id: number;
  teams: string;
  date: string;
  stadium: string;
  price: string;
}

@Component({
  selector: 'app-root',
  templateUrl: './matches.html',
})
class MatchList {
  readonly matches = signal<Match[]>([
    { id: 1, teams: 'Paris SG – Marseille', date: 'Samedi 16 janvier · 20 h 45', stadium: 'Parc des Princes', price: '35 €' },
    { id: 2, teams: 'Lyon – Lille', date: 'Dimanche 17 janvier · 18 h', stadium: 'Groupama Stadium', price: '25 €' },
  ]);

  readonly selectedMatch = signal<number | null>(null);
  readonly adminView = signal(false);
  readonly closedMatches = signal<number[]>([]);
  readonly selectedSeat = signal<string | null>(null);
  readonly checkoutMatch = signal<Match | null>(null);
  readonly paymentResult = signal<'success' | 'refused' | null>(null);
  readonly ticketNumber = signal<string | null>(null);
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
      price: new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' }).format(amount),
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

  acceptPayment(): void {
    this.ticketNumber.set(crypto.randomUUID());
    this.paymentResult.set('success');
  }
}

bootstrapApplication(MatchList).catch(console.error);
