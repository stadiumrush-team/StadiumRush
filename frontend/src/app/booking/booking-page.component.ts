import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { Match, matchName } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { Delivery } from '../notification/notification.models';
import { NotificationService } from '../notification/notification.service';
import { Payment } from '../payment/payment.models';
import { PaymentService } from '../payment/payment.service';
import { errorMessage, hasStatus } from '../shared/api-error';
import { ConfirmService } from '../shared/confirm.service';
import { MoneyPipe } from '../shared/money.pipe';
import { pollWhileVisible } from '../shared/polling';
import { TicketPassComponent } from '../ticket/ticket-pass.component';
import { Ticket } from '../ticket/ticket.models';
import { TicketService } from '../ticket/ticket.service';
import { BookingTrackingComponent } from './booking-tracking.component';
import { Booking } from './booking.models';
import { BookingService, PaymentScenario } from './booking.service';

interface TestCard {
  id: string;
  /** null : la banque applique le réglage choisi par l'administrateur. */
  scenario: PaymentScenario | null;
  name: string;
  detail: string;
}

// Aucun vrai numéro de carte n'est demandé : chaque carte de test provoque une réponse connue de la banque simulée
const TEST_CARDS: TestCard[] = [
  { id: 'normale', scenario: null, name: 'Carte normale', detail: 'Le paiement est accepté, sauf si l’administrateur simule un incident.' },
  { id: 'refusee', scenario: 'REFUSED', name: 'Carte refusée', detail: 'La banque refuse et la place est libérée.' },
  { id: 'lente', scenario: 'SLOW', name: 'Carte à réponse lente', detail: 'La banque met environ 8 secondes à répondre.' },
  { id: 'panne', scenario: 'FAILURE', name: 'Banque en panne', detail: 'Rien n’est débité, vous pouvez réessayer.' },
];

const REFRESH_MS = 2000;
const EMAIL_REFRESH_EVERY = 4;
// Le billet arrive par Kafka en une ou deux secondes. Au-delà de ces essais, il est demandé directement
const TICKET_FALLBACK_AFTER = 6;

@Component({
  selector: 'app-booking-page',
  imports: [BookingTrackingComponent, DatePipe, MoneyPipe, ReactiveFormsModule, RouterLink, TicketPassComponent],
  templateUrl: './booking-page.component.html',
})
export class BookingPageComponent implements OnInit {
  private readonly bookings = inject(BookingService);
  private readonly matches = inject(MatchService);
  private readonly payments = inject(PaymentService);
  private readonly tickets = inject(TicketService);
  private readonly notifications = inject(NotificationService);
  private readonly confirm = inject(ConfirmService);
  protected readonly auth = inject(AuthService);
  protected readonly matchName = matchName;
  protected readonly cards = TEST_CARDS;

  readonly id = input.required<string>();

  protected readonly booking = signal<Booking | null>(null);
  protected readonly match = signal<Match | null>(null);
  protected readonly payment = signal<Payment | null>(null);
  protected readonly ticket = signal<Ticket | null>(null);
  protected readonly delivery = signal<Delivery | null>(null);
  protected readonly loadError = signal<string | null>(null);
  protected readonly payError = signal<string | null>(null);
  protected readonly paying = signal(false);

  protected readonly form = new FormGroup({
    card: new FormControl(TEST_CARDS[0].id, { nonNullable: true }),
    accepted: new FormControl(false, { nonNullable: true, validators: Validators.requiredTrue }),
  });

  // Le temps restant vient du serveur, le navigateur ne fait que le décompter
  private readonly deadline = signal(0);
  private readonly clock = signal(performance.now());
  protected readonly remaining = computed(() => Math.max(0, Math.ceil((this.deadline() - this.clock()) / 1000)));
  protected readonly countdown = computed(() =>
    `${Math.floor(this.remaining() / 60)}:${String(this.remaining() % 60).padStart(2, '0')}`);

  /** Paiement parti, réponse de la banque pas encore connue : ni un succès, ni un refus. */
  protected readonly verifying = computed(() => {
    const status = this.payment()?.status;
    return this.booking()?.status === 'PENDING_PAYMENT' && (status === 'PENDING' || status === 'TO_VERIFY' || status === 'SUCCEEDED');
  });
  protected readonly stage = computed(() => {
    const status = this.booking()?.status;
    if (status === 'CONFIRMED') return 3;
    return status === 'PENDING_PAYMENT' ? 2 : 0;
  });

  private refreshes = 0;
  private ticketChecks = 0;

  constructor() {
    const timer = setInterval(() => this.clock.set(performance.now()), 500);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
    pollWhileVisible(() => this.refresh(), REFRESH_MS);
  }

  ngOnInit(): void {
    void this.load();
  }

  protected async load(): Promise<void> {
    this.loadError.set(null);
    try {
      const booking = await this.bookings.get(this.id());
      this.setBooking(booking);
      const [match] = await Promise.all([this.matches.get(booking.matchId).catch(() => null), this.loadFollowUp()]);
      this.match.set(match);
    } catch (error) {
      this.loadError.set(hasStatus(error, 404) || hasStatus(error, 403) || hasStatus(error, 400)
        ? 'Cette réservation n’existe pas dans votre compte.'
        : errorMessage(error, 'Votre réservation ne se charge pas pour le moment.'));
    }
  }

  protected async pay(): Promise<void> {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.paying()) return;
    const card = TEST_CARDS.find(item => item.id === this.form.value.card) ?? TEST_CARDS[0];
    this.paying.set(true);
    this.payError.set(null);
    try {
      this.setBooking(await this.bookings.pay(this.id(), card.scenario));
      await this.loadFollowUp();
    } catch (error) {
      // Pas de réponse à temps : on demande au service de paiement ce qui s'est vraiment passé
      await this.reload();
      if (this.booking()?.status === 'PENDING_PAYMENT' && !this.verifying()) {
        this.payError.set(this.payment()?.status === 'UNAVAILABLE'
          ? 'La banque ne répond pas. Rien n’a été débité : réessayez, votre place est toujours gardée.'
          : errorMessage(error, 'Le paiement n’a pas pu partir. Réessayez dans un instant.'));
      }
    } finally {
      this.paying.set(false);
    }
  }

  protected async cancel(): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Annuler cette réservation ?',
      text: 'La place sera libérée tout de suite et pourra être prise par quelqu’un d’autre.',
      action: 'Annuler la réservation',
      danger: true,
    });
    if (!confirmed) return;
    try {
      this.setBooking(await this.bookings.cancel(this.id()));
    } catch (error) {
      this.payError.set(errorMessage(error, 'L’annulation n’a pas abouti. Réessayez dans un instant.'));
      await this.reload();
    }
  }

  // Appelée toutes les deux secondes, elle ne demande que ce qui peut encore changer
  private async refresh(): Promise<void> {
    const booking = this.booking();
    if (!booking || this.paying()) return;
    this.refreshes++;
    if (booking.status === 'PENDING_PAYMENT') {
      if (this.verifying()) await this.followPayment();
      else if (this.remaining() === 0) await this.reload();
    } else if (booking.status === 'CONFIRMED' && !this.ticket()) {
      await this.followTicket();
    } else if (this.ticket() && this.delivery()?.status !== 'SENT' && this.refreshes % EMAIL_REFRESH_EVERY === 0) {
      await this.loadDelivery();
    } else if (booking.status === 'REFUND_REQUIRED' && this.payment()?.status !== 'REFUNDED') {
      this.payment.set(await this.payments.forBooking(booking.id));
    }
  }

  private async followPayment(): Promise<void> {
    await this.reload();
    // La banque a répondu mais la réservation l'ignore encore : la même demande renvoie ce résultat, sans second débit
    if (this.booking()?.status === 'PENDING_PAYMENT' && this.payment()?.status === 'SUCCEEDED') {
      this.setBooking(await this.bookings.pay(this.id(), null));
    }
  }

  private async followTicket(): Promise<void> {
    this.ticketChecks++;
    this.ticket.set(await this.tickets.forBooking(this.id())
      ?? (this.ticketChecks > TICKET_FALLBACK_AFTER ? await this.tickets.issue(this.id()) : null));
  }

  private async reload(): Promise<void> {
    try {
      this.setBooking(await this.bookings.get(this.id()));
      await this.loadFollowUp();
    } catch {
      // Réseau coupé : l'affichage garde le dernier état connu, un nouvel essai suit
    }
  }

  private async loadFollowUp(): Promise<void> {
    const [payment, ticket] = await Promise.all([
      this.payments.forBooking(this.id()).catch(() => this.payment()),
      this.booking()?.status === 'CONFIRMED' ? this.tickets.forBooking(this.id()).catch(() => null) : null,
    ]);
    this.payment.set(payment);
    this.ticket.set(ticket ?? this.ticket());
    if (this.ticket()) await this.loadDelivery();
  }

  private async loadDelivery(): Promise<void> {
    const code = this.ticket()?.ticketCode;
    const deliveries = await this.notifications.mine().catch(() => []);
    this.delivery.set(deliveries.find(item => item.ticketNumber === code) ?? null);
  }

  private setBooking(booking: Booking): void {
    this.booking.set(booking);
    this.clock.set(performance.now());
    this.deadline.set(performance.now() + booking.remainingSeconds * 1000);
  }
}
