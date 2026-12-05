import { Component, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';

@Component({
  selector: 'app-root',
  templateUrl: './matches.html',
})
class MatchList {
  readonly matches = [
    { id: 1, teams: 'Paris SG – Marseille', date: 'Samedi 16 janvier · 20 h 45', stadium: 'Parc des Princes', price: '35 €' },
    { id: 2, teams: 'Lyon – Lille', date: 'Dimanche 17 janvier · 18 h', stadium: 'Groupama Stadium', price: '25 €' },
  ];

  readonly selectedMatch = signal<number | null>(null);
  readonly selectedSeat = signal<string | null>(null);
  readonly checkoutMatch = signal<(typeof this.matches)[number] | null>(null);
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
