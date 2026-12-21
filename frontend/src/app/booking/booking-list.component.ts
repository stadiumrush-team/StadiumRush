import { Component, OnDestroy, OnInit, inject, input, output, signal } from '@angular/core';
import {
  BOOKING_STATUS_META,
  BookingResponse,
  BookingStatus,
  formatCountdown,
} from './booking.models';
import { BookingApiError, BookingService } from './booking.service';

@Component({
  selector: 'app-booking-list',
  template: `
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-4">
      <div>
        <h1 class="h2 mb-1">Mes réservations</h1>
        <p class="text-secondary mb-0">Suivi des blocages en cours, confirmations et échecs</p>
      </div>
      <button type="button" class="btn btn-outline-primary btn-sm" (click)="refresh()" [disabled]="loading()">
        {{ loading() ? 'Actualisation…' : 'Actualiser' }}
      </button>
    </div>

    @if (notice(); as msg) {
      <div class="alert alert-info py-2 px-3 small" role="status">{{ msg }}</div>
    }

    @if (errorMessage(); as err) {
      <div class="alert alert-danger" role="alert">{{ err }}</div>
    }

    <div class="list-group shadow-sm">
      @for (item of items(); track item.id) {
        <article class="list-group-item p-3">
          <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
            <div>
              <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
                <h2 class="h6 mb-0">Match #{{ item.matchId }} · {{ item.seatLabel || ('Place ' + item.seatId) }}</h2>
                <span class="badge" [class]="statusMeta(item.status).badgeClass">
                  {{ statusMeta(item.status).label }}
                </span>
              </div>
              <p class="mb-1">
                Montant : <strong>{{ formatPrice(item.amount, item.currency) }}</strong>
                @if (item.status === 'PENDING_PAYMENT') {
                  · Temps restant :
                  <strong [class.text-danger]="remainingFor(item) <= 60">
                    {{ formatTime(remainingFor(item)) }}
                  </strong>
                }
              </p>
              <p class="small text-secondary mb-0 text-break">Référence : {{ item.id }}</p>
              @if (item.paymentReference) {
                <p class="small text-secondary mb-0">Paiement : {{ item.paymentReference }}</p>
              }
              @if (item.failureReason) {
                <p class="small text-danger mb-0 mt-1">{{ item.failureReason }}</p>
              }
            </div>

            @if (item.status === 'PENDING_PAYMENT') {
              <div class="d-flex flex-wrap gap-2">
                <button type="button" class="btn btn-primary btn-sm" (click)="resumeRequested.emit(item)">
                  Reprendre le paiement
                </button>
                <button type="button" class="btn btn-outline-danger btn-sm" (click)="cancelRequested.emit(item)">
                  Annuler
                </button>
              </div>
            }
          </div>
        </article>
      } @empty {
        <div class="list-group-item p-4 text-secondary">
          Vous n’avez pas encore de réservation. Sélectionnez un match et une place pour commencer.
        </div>
      }
    </div>
  `,
})
export class BookingListComponent implements OnInit, OnDestroy {
  private readonly bookingService = inject(BookingService);
  private timerId: ReturnType<typeof setInterval> | null = null;

  readonly localBookings = input<BookingResponse[]>([]);
  readonly resumeRequested = output<BookingResponse>();
  readonly cancelRequested = output<BookingResponse>();

  readonly items = signal<BookingResponse[]>([]);
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly notice = signal<string | null>(null);
  private readonly tick = signal(0);

  ngOnInit(): void {
    void this.refresh();
    this.timerId = setInterval(() => this.tick.update(v => v + 1), 1000);
  }

  ngOnDestroy(): void {
    if (this.timerId !== null) {
      clearInterval(this.timerId);
      this.timerId = null;
    }
  }

  statusMeta(status: BookingStatus) {
    return BOOKING_STATUS_META[status];
  }

  formatPrice(amount: number, currency: string): string {
    return new Intl.NumberFormat('fr-FR', {
      style: 'currency',
      currency: currency || 'EUR',
    }).format(amount);
  }

  formatTime(seconds: number): string {
    return formatCountdown(seconds);
  }

  remainingFor(item: BookingResponse): number {
    this.tick();
    if (item.status !== 'PENDING_PAYMENT' || !item.lockExpiresAt) return 0;
    const expiresMs = new Date(item.lockExpiresAt).getTime();
    return Math.max(0, Math.floor((expiresMs - Date.now()) / 1000));
  }

  async refresh(): Promise<void> {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.notice.set(null);

    try {
      const serverBookings = await this.bookingService.getMyBookings();
      this.items.set(serverBookings);
    } catch (err) {
      if (err instanceof BookingApiError && err.isOffline) {
        this.items.set(this.localBookings());
        this.notice.set('API non joignable : affichage des réservations de la session locale.');
      } else {
        this.items.set(this.localBookings());
        this.errorMessage.set(err instanceof Error ? err.message : 'Erreur lors du chargement.');
      }
    } finally {
      this.loading.set(false);
    }
  }
}
