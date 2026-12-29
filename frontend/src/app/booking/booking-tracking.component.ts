import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { Delivery, deliveryError } from '../notification/notification.models';
import { Payment } from '../payment/payment.models';
import { Ticket } from '../ticket/ticket.models';
import { Booking } from './booking.models';

interface Step {
  title: string;
  detail: string;
  time: string | null;
  state: 'done' | 'current' | 'failed' | 'todo';
}

const step = (state: Step['state'], title: string, detail = '', time: string | null = null): Step =>
  ({ state, title, detail, time });

/** Suivi d'une réservation, étape par étape, avec les informations de chaque service. */
@Component({
  selector: 'app-booking-tracking',
  imports: [DatePipe],
  template: `
    <ol class="tracking">
      @for (item of steps(); track item.title) {
        <li class="is-{{ item.state }}" [attr.aria-current]="item.state === 'current' ? 'step' : null">
          <strong>{{ item.title }}</strong>
          @if (item.detail) { <span>{{ item.detail }}</span> }
          @if (item.time) { <time>{{ item.time | date: "d MMMM 'à' HH:mm:ss" }}</time> }
        </li>
      }
    </ol>
  `,
})
export class BookingTrackingComponent {
  readonly booking = input.required<Booking>();
  readonly payment = input<Payment | null>(null);
  readonly ticket = input<Ticket | null>(null);
  readonly delivery = input<Delivery | null>(null);

  protected readonly steps = computed<Step[]>(() => {
    const booking = this.booking();
    const seat = step('done', 'Place gardée', booking.seatLabel, booking.createdAt);
    const payment = this.paymentStep(booking);
    if (payment.state === 'failed') return [seat, payment];
    return [seat, payment, this.ticketStep(booking), this.emailStep(), this.entryStep()];
  });

  private paymentStep(booking: Booking): Step {
    const payment = this.payment();
    switch (booking.status) {
      case 'CONFIRMED':
        return step('done', 'Paiement accepté', `Référence ${booking.paymentReference}`, payment?.updatedAt ?? null);
      case 'PENDING_PAYMENT':
        return payment?.status === 'PENDING' || payment?.status === 'TO_VERIFY'
          ? step('current', 'Paiement à vérifier', 'La banque n’a pas encore répondu')
          : step('current', 'Paiement attendu');
      case 'PAYMENT_FAILED':
        return step('failed', 'Paiement refusé', 'La place a été libérée', booking.updatedAt);
      case 'EXPIRED':
        return step('failed', 'Délai de paiement dépassé', 'La place a été libérée', booking.updatedAt);
      case 'CANCELLED':
        return step('failed', 'Réservation annulée', booking.failureReason ?? '', booking.updatedAt);
      case 'REFUND_REQUIRED':
        return step('failed', 'Paiement arrivé trop tard',
          payment?.status === 'REFUNDED' ? 'Le montant a été remboursé' : 'Le remboursement est en cours', booking.updatedAt);
    }
  }

  private ticketStep(booking: Booking): Step {
    const ticket = this.ticket();
    if (ticket) return step('done', 'Billet émis', `Numéro ${ticket.ticketCode}`, ticket.issuedAt);
    return step(booking.status === 'CONFIRMED' ? 'current' : 'todo', 'Billet émis');
  }

  private emailStep(): Step {
    const delivery = this.delivery();
    if (delivery?.status === 'SENT') return step('done', 'E-mail de confirmation envoyé', '', delivery.sentAt);
    if (delivery?.status === 'FAILED') {
      return step('current', 'E-mail pas encore envoyé',
        [deliveryError(delivery.lastError), 'nouvel essai automatique'].filter(Boolean).join(', '));
    }
    return step(this.ticket() ? 'current' : 'todo', 'E-mail de confirmation', this.ticket() ? 'Envoi en cours' : '');
  }

  private entryStep(): Step {
    const validatedAt = this.ticket()?.validatedAt ?? null;
    return step(validatedAt ? 'done' : 'todo', 'Entrée au stade', validatedAt ? 'Billet contrôlé' : '', validatedAt);
  }
}
