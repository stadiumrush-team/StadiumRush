import { DatePipe } from '@angular/common';
import { Component, computed, inject, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Match, matchName } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { MoneyPipe } from '../shared/money.pipe';
import { pollWhileVisible } from '../shared/polling';
import { StatusLabelComponent } from '../shared/status-label.component';
import { BOOKING_LABELS, Booking } from './booking.models';
import { BookingService } from './booking.service';

interface Row {
  booking: Booking;
  match: Match | null;
}

const REFRESH_MS = 15000;

@Component({
  selector: 'app-booking-list',
  imports: [DatePipe, MoneyPipe, RouterLink, StatusLabelComponent],
  templateUrl: './booking-list.component.html',
})
export class BookingListComponent {
  private readonly bookings = inject(BookingService);
  private readonly matches = inject(MatchService);
  protected readonly labels = BOOKING_LABELS;

  protected readonly rows = resource({ loader: () => this.load() });
  protected readonly groups = computed(() => {
    const rows = this.rows.hasValue() ? this.rows.value() : [];
    const pick = (...statuses: Booking['status'][]) => rows.filter(row => statuses.includes(row.booking.status));
    return [
      { title: 'À payer', rows: pick('PENDING_PAYMENT') },
      { title: 'Confirmées', rows: pick('CONFIRMED') },
      { title: 'Non abouties', rows: pick('PAYMENT_FAILED', 'EXPIRED', 'CANCELLED', 'REFUND_REQUIRED') },
    ].filter(group => group.rows.length);
  });

  constructor() {
    pollWhileVisible(async () => { this.rows.reload(); }, REFRESH_MS);
  }

  protected title(row: Row): string {
    return row.match ? matchName(row.match) : `Match n° ${row.booking.matchId}`;
  }

  private async load(): Promise<Row[]> {
    const bookings = await this.bookings.mine();
    const ids = [...new Set(bookings.map(booking => booking.matchId))];
    const matches = new Map(await Promise.all(ids.map(async id =>
      [id, await this.matches.get(id).catch(() => null)] as const)));
    return bookings.map(booking => ({ booking, match: matches.get(booking.matchId) ?? null }));
  }
}
