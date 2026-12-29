import { DatePipe, PercentPipe } from '@angular/common';
import { Component, computed, inject, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatchSales } from '../booking/booking.models';
import { BookingService } from '../booking/booking.service';
import { AdminMatch, SALE_LABELS, matchName, saleState } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { NotificationService } from '../notification/notification.service';
import { PaymentService } from '../payment/payment.service';
import { Occupancy } from '../seat/seat.models';
import { SeatService } from '../seat/seat.service';
import { MoneyPipe } from '../shared/money.pipe';
import { pollWhileVisible } from '../shared/polling';
import { StatusLabelComponent } from '../shared/status-label.component';
import { OccupancyBarComponent } from './occupancy-bar.component';
import { ServiceStatusComponent } from './service-status.component';

const REFRESH_MS = 15000;

@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, MoneyPipe, OccupancyBarComponent, PercentPipe, RouterLink, ServiceStatusComponent, StatusLabelComponent],
  templateUrl: './dashboard.component.html',
})
export class DashboardComponent {
  private readonly matches = inject(MatchService);
  private readonly seats = inject(SeatService);
  private readonly bookings = inject(BookingService);
  private readonly payments = inject(PaymentService);
  private readonly notifications = inject(NotificationService);
  protected readonly matchName = matchName;

  protected readonly data = resource({ loader: () => this.load() });

  protected readonly rows = computed(() => {
    if (!this.data.hasValue()) return [];
    const { matches, sales, occupancies } = this.data.value();
    return matches.map((item, index) => {
      const own = sales?.find(sale => sale.matchId === item.match.id);
      const counts = own?.counts ?? {};
      return {
        item,
        sale: SALE_LABELS[saleState(item.match)],
        seats: occupancies[index],
        revenue: sales ? own?.revenue ?? 0 : null,
        pending: counts.PENDING_PAYMENT ?? 0,
        lost: (counts.PAYMENT_FAILED ?? 0) + (counts.EXPIRED ?? 0) + (counts.CANCELLED ?? 0) + (counts.REFUND_REQUIRED ?? 0),
      };
    });
  });

  protected readonly totals = computed(() => {
    const rows = this.rows();
    const sum = (pick: (row: (typeof rows)[number]) => number) => rows.reduce((total, row) => total + pick(row), 0);
    const salesKnown = rows.every(row => row.revenue !== null);
    const seatsKnown = rows.every(row => row.seats || !row.item.seatsPrepared);
    const seats = sum(row => (row.seats ? row.seats.sold + row.seats.locked + row.seats.available : 0));
    const sold = sum(row => row.seats?.sold ?? 0);
    // Un service qui ne répond pas donne « indisponible », jamais un faux zéro
    return {
      sales: salesKnown ? { revenue: sum(row => row.revenue ?? 0), pending: sum(row => row.pending), lost: sum(row => row.lost) } : null,
      places: seatsKnown ? { sold, seats, rate: seats ? sold / seats : 0 } : null,
    };
  });

  /** Ce qui attend une action de l'administrateur. */
  protected readonly tasks = computed(() => {
    if (!this.data.hasValue()) return [];
    const { matches, toVerify, failedEmails } = this.data.value();
    const tasks: { text: string; link: unknown[]; query?: Record<string, string> }[] = [];
    for (const item of matches) {
      if (item.match.status === 'DRAFT') {
        tasks.push({ text: `${matchName(item.match)} est encore un brouillon`, link: ['/admin/matchs', item.match.id] });
      }
    }
    if (toVerify) tasks.push({ text: `${toVerify} paiement${toVerify > 1 ? 's' : ''} à vérifier`, link: ['/admin/paiements'] });
    if (failedEmails) tasks.push({ text: `${failedEmails} e-mail${failedEmails > 1 ? 's' : ''} en échec`, link: ['/admin/emails'] });
    return tasks;
  });

  constructor() {
    pollWhileVisible(async () => { this.data.reload(); }, REFRESH_MS);
  }

  // Un service arrêté ne vide pas tout l'écran : seule sa partie manque
  private async load() {
    const [matches, sales, toVerify, failedEmails] = await Promise.all([
      this.matches.listForAdmin(),
      this.bookings.sales().catch((): MatchSales[] | null => null),
      this.payments.listForAdmin(['PENDING', 'TO_VERIFY']).then(list => list.length, () => 0),
      this.notifications.history().then(list => list.filter(item => item.status === 'FAILED').length, () => 0),
    ]);
    return { matches, sales, toVerify, failedEmails, occupancies: await this.occupancies(matches) };
  }

  private occupancies(matches: AdminMatch[]): Promise<(Occupancy | null)[]> {
    return Promise.all(matches.map(item => this.seats.occupancy(item.match.id).catch(() => null)));
  }
}
