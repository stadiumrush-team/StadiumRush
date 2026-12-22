import { provideHttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { BookingListComponent } from './app/booking/booking-list.component';
import { BookingPanelComponent } from './app/booking/booking-panel.component';
import { BookingResponse } from './app/booking/booking.models';
import { BookingApiError, BookingService } from './app/booking/booking.service';

interface Match {
  id: number;
  teams: string;
  date: string;
  stadium: string;
  price: number;
}

interface DemoSeat {
  id: number;
  number: string;
  status: string;
  available: boolean;
}

interface DemoTicket {
  number: string;
  match: Match;
  seat: string;
}

@Component({
  selector: 'app-root',
  imports: [BookingPanelComponent, BookingListComponent],
  templateUrl: './matches.html',
})
class MatchList {
  private readonly bookingService = inject(BookingService);

  readonly matches = signal<Match[]>([
    { id: 1, teams: 'Paris SG – Marseille', date: 'Samedi 16 janvier · 20 h 45', stadium: 'Parc des Princes', price: 35 },
    { id: 2, teams: 'Lyon – Lille', date: 'Dimanche 17 janvier · 18 h', stadium: 'Groupama Stadium', price: 25 },
  ]);

  readonly selectedMatch = signal<number | null>(null);
  readonly view = signal<'matches' | 'bookings' | 'tickets' | 'admin'>('matches');
  readonly closedMatches = signal<number[]>([]);
  readonly selectedSeat = signal<DemoSeat | null>(null);
  readonly checkoutMatch = signal<Match | null>(null);
  readonly activeBooking = signal<BookingResponse | null>(null);
  readonly sessionBookings = signal<BookingResponse[]>([]);
  readonly demoTickets = signal<DemoTicket[]>([]);
  private readonly euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });

  readonly seats: DemoSeat[] = [
    { id: 101, number: 'A12', status: 'Disponible', available: true },
    { id: 102, number: 'A13', status: 'Réservée', available: false },
    { id: 103, number: 'A14', status: 'Vendue', available: false },
    { id: 104, number: 'A15', status: 'Disponible', available: true },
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

  startCheckout(match: Match): void {
    if (!this.selectedSeat()) return;
    this.activeBooking.set(null);
    this.checkoutMatch.set(match);
  }

  onBookingUpdated(updated: BookingResponse): void {
    this.sessionBookings.update(list => {
      const exists = list.some(b => b.id === updated.id);
      if (exists) {
        return list.map(b => (b.id === updated.id ? updated : b));
      }
      return [updated, ...list];
    });
  }

  onBookingConfirmed(confirmed: BookingResponse): void {
    const match = this.matches().find(m => m.id === confirmed.matchId);
    if (!match) return;
    const alreadyExists = this.demoTickets().some(t => t.number === confirmed.id);
    if (!alreadyExists) {
      this.demoTickets.update(tickets => [
        ...tickets,
        {
          number: confirmed.id,
          match,
          seat: confirmed.seatLabel || `Place ${confirmed.seatId}`,
        },
      ]);
    }
  }

  resumeBooking(booking: BookingResponse): void {
    const match = this.matches().find(m => m.id === booking.matchId) ?? {
      id: booking.matchId,
      teams: `Match #${booking.matchId}`,
      date: 'Horaire à confirmer',
      stadium: 'Stade StadiumRush',
      price: booking.amount,
    };
    this.selectedSeat.set({
      id: booking.seatId,
      number: booking.seatLabel || `Place ${booking.seatId}`,
      status: 'Réservée',
      available: false,
    });
    this.activeBooking.set(booking);
    this.checkoutMatch.set(match);
    this.view.set('matches');
  }

  async cancelFromList(booking: BookingResponse): Promise<void> {
    try {
      const cancelled = await this.bookingService.cancelBooking(booking.id);
      this.onBookingUpdated(cancelled);
      this.resumeBooking(cancelled);
    } catch (err) {
      if (err instanceof BookingApiError && err.isOffline) {
        const cancelled: BookingResponse = {
          ...booking,
          status: 'CANCELLED',
          failureReason: 'Annulée par le client',
          remainingSeconds: 0,
          updatedAt: new Date().toISOString(),
        };
        this.onBookingUpdated(cancelled);
        this.resumeBooking(cancelled);
        return;
      }
      this.resumeBooking(booking);
    }
  }

  returnFromCheckout(): void {
    const current = this.activeBooking();
    if (current && current.status === 'CONFIRMED') {
      this.selectedMatch.set(null);
      this.selectedSeat.set(null);
    }
    this.activeBooking.set(null);
    this.checkoutMatch.set(null);
  }

  showBookings(): void {
    this.activeBooking.set(null);
    this.checkoutMatch.set(null);
    this.view.set('bookings');
  }

  showTickets(): void {
    this.activeBooking.set(null);
    this.checkoutMatch.set(null);
    this.view.set('tickets');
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

bootstrapApplication(MatchList, {
  providers: [provideHttpClient()],
}).catch(console.error);
