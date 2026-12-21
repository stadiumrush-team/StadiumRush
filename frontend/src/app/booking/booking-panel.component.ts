import {
  Component,
  OnDestroy,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import {
  BOOKING_STATUS_META,
  BookingResponse,
  BookingStatus,
  PaymentScenario,
  formatCountdown,
} from './booking.models';
import { BookingApiError, BookingService } from './booking.service';

const LOCK_DURATION_SECONDS = 300;

@Component({
  selector: 'app-booking-panel',
  templateUrl: './booking-panel.component.html',
})
export class BookingPanelComponent implements OnInit, OnDestroy {
  private readonly bookingService = inject(BookingService);
  private readonly formatter = new Intl.NumberFormat('fr-FR', {
    style: 'currency',
    currency: 'EUR',
  });
  private timerId: ReturnType<typeof setInterval> | null = null;

  readonly matchId = input.required<number>();
  readonly seatId = input.required<number>();
  readonly seatLabel = input.required<string>();
  readonly matchTeams = input.required<string>();
  readonly matchDate = input.required<string>();
  readonly matchStadium = input.required<string>();
  readonly fallbackPrice = input.required<number>();
  readonly initialBooking = input<BookingResponse | null>(null);

  readonly bookingUpdated = output<BookingResponse>();
  readonly bookingConfirmed = output<BookingResponse>();
  readonly backRequested = output<void>();

  readonly booking = signal<BookingResponse | null>(null);
  readonly remainingSeconds = signal(0);
  readonly loading = signal(false);
  readonly demoMode = signal(false);
  readonly selectedScenario = signal<PaymentScenario>('SUCCESS');
  readonly errorMessage = signal<string | null>(null);
  readonly infoMessage = signal<string | null>(null);

  readonly formattedTimer = computed(() => formatCountdown(this.remainingSeconds()));
  readonly progressPercent = computed(() =>
    Math.min(100, Math.max(0, Math.round((this.remainingSeconds() / LOCK_DURATION_SECONDS) * 100))),
  );
  readonly formattedAmount = computed(() => {
    const current = this.booking();
    if (current) {
      return new Intl.NumberFormat('fr-FR', {
        style: 'currency',
        currency: current.currency || 'EUR',
      }).format(current.amount);
    }
    return this.formatter.format(this.fallbackPrice());
  });

  ngOnInit(): void {
    const existing = this.initialBooking();
    if (existing) {
      this.applyBooking(existing);
    } else {
      void this.lockAndCreate();
    }
  }

  ngOnDestroy(): void {
    this.stopTimer();
  }

  statusMeta(status: BookingStatus) {
    return BOOKING_STATUS_META[status];
  }

  async lockAndCreate(): Promise<void> {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.infoMessage.set(null);

    try {
      const created = await this.bookingService.createBooking({
        matchId: this.matchId(),
        seatId: this.seatId(),
      });
      this.demoMode.set(false);
      this.applyBooking(created);
      this.infoMessage.set('Place bloquée pour 5 minutes. Finalisez votre paiement avant expiration.');
    } catch (err) {
      if (err instanceof BookingApiError && err.isOffline) {
        this.startDemoBooking();
      } else {
        this.errorMessage.set(err instanceof Error ? err.message : 'Erreur lors du blocage de la place.');
      }
    } finally {
      this.loading.set(false);
    }
  }

  startDemoBooking(): void {
    this.demoMode.set(true);
    this.errorMessage.set(null);
    this.infoMessage.set(null);
    const now = new Date();
    const expires = new Date(now.getTime() + LOCK_DURATION_SECONDS * 1000);
    const demoBooking: BookingResponse = {
      id: crypto.randomUUID(),
      matchId: this.matchId(),
      seatId: this.seatId(),
      seatLabel: `Place ${this.seatLabel()}`,
      sectionCode: 'A',
      customerId: 'client.test',
      amount: this.fallbackPrice(),
      currency: 'EUR',
      status: 'PENDING_PAYMENT',
      lockExpiresAt: expires.toISOString(),
      remainingSeconds: LOCK_DURATION_SECONDS,
      serverTime: now.toISOString(),
      paymentReference: null,
      failureReason: null,
      createdAt: now.toISOString(),
      updatedAt: now.toISOString(),
    };
    this.applyBooking(demoBooking);
  }

  async pay(): Promise<void> {
    const current = this.booking();
    if (!current || this.loading()) return;

    if (this.remainingSeconds() <= 0) {
      this.markExpiredLocally();
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);
    this.infoMessage.set(null);

    if (this.demoMode()) {
      this.simulateDemoPayment(current, this.selectedScenario());
      this.loading.set(false);
      return;
    }

    try {
      const updated = await this.bookingService.payBooking(current.id, this.selectedScenario());
      this.applyBooking(updated);
      if (updated.status === 'CONFIRMED') {
        this.infoMessage.set('Paiement accepté ! Votre réservation est confirmée.');
        this.bookingConfirmed.emit(updated);
      }
    } catch (err) {
      if (err instanceof BookingApiError && err.booking) {
        this.applyBooking(err.booking);
      }
      this.errorMessage.set(err instanceof Error ? err.message : 'Le paiement a échoué.');
    } finally {
      this.loading.set(false);
    }
  }

  async cancel(): Promise<void> {
    const current = this.booking();
    if (!current || this.loading()) return;

    this.loading.set(true);
    this.errorMessage.set(null);
    this.infoMessage.set(null);

    if (this.demoMode()) {
      this.applyBooking({
        ...current,
        status: 'CANCELLED',
        failureReason: 'Annulée par le client',
        remainingSeconds: 0,
        updatedAt: new Date().toISOString(),
      });
      this.infoMessage.set('Réservation annulée et place libérée.');
      this.loading.set(false);
      return;
    }

    try {
      const cancelled = await this.bookingService.cancelBooking(current.id);
      this.applyBooking(cancelled);
      this.infoMessage.set('Réservation annulée et place libérée.');
    } catch (err) {
      this.errorMessage.set(err instanceof Error ? err.message : "Impossible d'annuler la réservation.");
    } finally {
      this.loading.set(false);
    }
  }

  private simulateDemoPayment(current: BookingResponse, scenario: PaymentScenario): void {
    const now = new Date().toISOString();
    if (scenario === 'SUCCESS') {
      const confirmed: BookingResponse = {
        ...current,
        status: 'CONFIRMED',
        paymentReference: `PAY-${crypto.randomUUID().slice(0, 8).toUpperCase()}`,
        failureReason: null,
        remainingSeconds: 0,
        updatedAt: now,
      };
      this.applyBooking(confirmed);
      this.infoMessage.set('Paiement simulé accepté ! Réservation confirmée.');
      this.bookingConfirmed.emit(confirmed);
    } else if (scenario === 'REFUSED') {
      const failed: BookingResponse = {
        ...current,
        status: 'PAYMENT_FAILED',
        paymentReference: `PAY-${crypto.randomUUID().slice(0, 8).toUpperCase()}`,
        failureReason: 'Paiement refusé par la banque (scénario de test). La place a été libérée.',
        remainingSeconds: 0,
        updatedAt: now,
      };
      this.applyBooking(failed);
      this.errorMessage.set(failed.failureReason);
    } else {
      this.errorMessage.set(
        'Le service de paiement est temporairement indisponible (Resilience4j fallback). Votre place reste bloquée pendant le décompte.',
      );
    }
  }

  private applyBooking(next: BookingResponse): void {
    this.booking.set(next);
    this.bookingUpdated.emit(next);
    this.stopTimer();

    if (next.status === 'PENDING_PAYMENT') {
      const seconds = Math.max(0, next.remainingSeconds);
      this.remainingSeconds.set(seconds);
      if (seconds <= 0) {
        this.markExpiredLocally();
        return;
      }
      this.timerId = setInterval(() => {
        const updated = this.remainingSeconds() - 1;
        this.remainingSeconds.set(Math.max(0, updated));
        if (updated <= 0) {
          this.markExpiredLocally();
        }
      }, 1000);
    } else {
      this.remainingSeconds.set(0);
    }
  }

  private markExpiredLocally(): void {
    this.stopTimer();
    const current = this.booking();
    if (!current || current.status !== 'PENDING_PAYMENT') return;
    const expired: BookingResponse = {
      ...current,
      status: 'EXPIRED',
      failureReason: 'Le blocage de 5 minutes a expiré. La place a été libérée.',
      remainingSeconds: 0,
      updatedAt: new Date().toISOString(),
    };
    this.booking.set(expired);
    this.bookingUpdated.emit(expired);
    this.errorMessage.set(expired.failureReason);
  }

  private stopTimer(): void {
    if (this.timerId !== null) {
      clearInterval(this.timerId);
      this.timerId = null;
    }
  }
}
