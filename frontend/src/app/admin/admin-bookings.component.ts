import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, linkedSignal, numberAttribute, resource, signal } from '@angular/core';
import { Router } from '@angular/router';
import { BookingTrackingComponent } from '../booking/booking-tracking.component';
import { BOOKING_LABELS, Booking, BookingStatus } from '../booking/booking.models';
import { BookingService } from '../booking/booking.service';
import { matchName } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { NotificationService } from '../notification/notification.service';
import { PaymentService } from '../payment/payment.service';
import { errorMessage } from '../shared/api-error';
import { ConfirmService } from '../shared/confirm.service';
import { MoneyPipe } from '../shared/money.pipe';
import { StatusLabelComponent } from '../shared/status-label.component';
import { ToastService } from '../shared/toast.service';
import { TicketService } from '../ticket/ticket.service';
import { CustomerNameComponent } from '../user/customer-name.component';

@Component({
  selector: 'app-admin-bookings',
  imports: [BookingTrackingComponent, CustomerNameComponent, DatePipe, MoneyPipe, StatusLabelComponent],
  templateUrl: './admin-bookings.component.html',
})
export class AdminBookingsComponent {
  private readonly bookings = inject(BookingService);
  private readonly matches = inject(MatchService);
  private readonly payments = inject(PaymentService);
  private readonly tickets = inject(TicketService);
  private readonly notifications = inject(NotificationService);
  private readonly confirm = inject(ConfirmService);
  private readonly toasts = inject(ToastService);
  private readonly router = inject(Router);
  protected readonly labels = BOOKING_LABELS;
  protected readonly statuses = Object.keys(BOOKING_LABELS) as BookingStatus[];
  protected readonly matchName = matchName;

  // Les filtres sont dans l'adresse : ?match=1&etat=CONFIRMED
  readonly match = input(null, { transform: (value: unknown) => numberAttribute(value, 0) || null });
  readonly etat = input<BookingStatus | null, string | undefined>(null, {
    transform: value => (value && value in BOOKING_LABELS ? value as BookingStatus : null),
  });
  protected readonly page = linkedSignal({ source: () => [this.match(), this.etat()], computation: () => 0 });

  protected readonly matchList = resource({ loader: () => this.matches.listForAdmin() });
  protected readonly result = resource({
    params: () => ({ matchId: this.match(), status: this.etat(), page: this.page() }),
    loader: ({ params }) => this.bookings.search(params),
  });
  private readonly names = computed(() => new Map(
    (this.matchList.hasValue() ? this.matchList.value() : []).map(item => [item.match.id, matchName(item.match)])));

  protected readonly openId = signal<string | null>(null);
  protected readonly followUp = resource({
    params: () => this.openId() ?? undefined,
    loader: async ({ params: id }) => {
      const [payment, ticket, deliveries] = await Promise.all([
        this.payments.forBooking(id).catch(() => null),
        this.tickets.forBooking(id).catch(() => null),
        this.notifications.history().catch(() => []),
      ]);
      return { payment, ticket, delivery: deliveries.find(item => item.ticketNumber === ticket?.ticketCode) ?? null };
    },
  });

  protected nameOf(matchId: number): string {
    return this.names().get(matchId) ?? `Match n° ${matchId}`;
  }

  protected filter(changes: { match?: string | null; etat?: string | null }): void {
    void this.router.navigate([], { queryParams: changes, queryParamsHandling: 'merge', replaceUrl: true });
  }

  protected toggle(id: string): void {
    this.openId.update(open => (open === id ? null : id));
  }

  protected async cancel(booking: Booking): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Annuler cette réservation ?',
      text: `${booking.seatLabel} redeviendra libre. Le client verra que l’administrateur a annulé.`,
      action: 'Annuler la réservation',
      danger: true,
    });
    if (!confirmed) return;
    try {
      await this.bookings.cancel(booking.id);
      this.toasts.success('Réservation annulée, la place est libre.');
    } catch (error) {
      this.toasts.error(errorMessage(error, 'L’annulation n’a pas abouti. Réessayez dans un instant.'));
    }
    this.result.reload();
  }
}
