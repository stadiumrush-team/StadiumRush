import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, numberAttribute, resource, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { BookingService } from '../booking/booking.service';
import { errorMessage, hasStatus } from '../shared/api-error';
import { MoneyPipe } from '../shared/money.pipe';
import { pollWhileVisible } from '../shared/polling';
import { StatusLabelComponent } from '../shared/status-label.component';
import { SeatGridComponent } from '../seat/seat-grid.component';
import { Seat, SeatPlan } from '../seat/seat.models';
import { SeatService } from '../seat/seat.service';
import { StadiumMapComponent } from '../seat/stadium-map.component';
import { SALE_LABELS, matchName, saleState } from './match.models';
import { MatchService } from './match.service';

const PLAN_REFRESH_MS = 5000;

@Component({
  selector: 'app-match-page',
  imports: [DatePipe, MoneyPipe, RouterLink, SeatGridComponent, StadiumMapComponent, StatusLabelComponent],
  templateUrl: './match-page.component.html',
})
export class MatchPageComponent {
  private readonly matches = inject(MatchService);
  private readonly seats = inject(SeatService);
  private readonly bookings = inject(BookingService);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);
  protected readonly labels = SALE_LABELS;
  protected readonly matchName = matchName;

  readonly id = input.required({ transform: numberAttribute });
  /** Place déjà choisie avant la connexion, gardée dans l'adresse. */
  readonly place = input<string>();

  protected readonly details = resource({
    params: () => this.id(),
    loader: async ({ params: id }) => {
      const [match, prices] = await Promise.all([this.matches.get(id), this.matches.prices(id)]);
      return { match, prices };
    },
  });
  protected readonly notFound = computed(() => hasStatus(this.details.error(), 404));
  protected readonly state = computed(() =>
    this.details.hasValue() ? saleState(this.details.value().match) : 'closed');
  protected readonly canBook = computed(() => this.state() === 'open' && !this.auth.isAdmin());

  protected readonly plan = signal<SeatPlan | null>(null);
  protected readonly planError = signal<string | null>(null);
  protected readonly section = signal<string | null>(null);
  protected readonly seat = signal<Seat | null>(null);
  protected readonly lostSeat = signal<string | null>(null);
  protected readonly bookingError = signal<string | null>(null);
  protected readonly booking = signal(false);
  private idempotencyKey = '';

  /** Les sections avec leur tarif et le nombre de places encore libres. */
  protected readonly blocks = computed(() => {
    const prices = this.details.hasValue() ? this.details.value().prices : [];
    return (this.plan()?.sections ?? []).map(section => {
      const price = prices.find(item => item.sectionCode === section.sectionCode);
      return {
        code: section.sectionCode,
        category: price?.category ?? 'Tribune',
        price: price?.price ?? null,
        currency: price?.currency ?? null,
        total: section.seats.length,
        free: section.seats.filter(seat => seat.status === 'AVAILABLE').length,
      };
    });
  });
  protected readonly block = computed(() => this.blocks().find(block => block.code === this.section()));
  protected readonly sectionSeats = computed(() =>
    this.plan()?.sections.find(section => section.sectionCode === this.section())?.seats ?? []);

  constructor() {
    effect(() => {
      const id = this.id();
      untracked(() => void this.openPlan(id));
    });
    pollWhileVisible(() => this.refreshPlan(), PLAN_REFRESH_MS);
  }

  protected chooseSection(code: string): void {
    this.section.set(code);
    if (this.seat() && !this.sectionSeats().some(seat => seat.id === this.seat()?.id)) this.chooseSeat(null);
  }

  protected chooseSeat(seat: Seat | null): void {
    this.seat.set(seat);
    this.lostSeat.set(null);
    this.bookingError.set(null);
    // Une clé par place choisie : cliquer deux fois sur « Réserver » ne crée qu'une réservation
    this.idempotencyKey = seat ? crypto.randomUUID() : '';
    void this.router.navigate([], { queryParams: { place: seat?.id ?? null }, replaceUrl: true });
  }

  protected async book(): Promise<void> {
    const seat = this.seat();
    if (!seat || this.booking()) return;
    this.booking.set(true);
    this.bookingError.set(null);
    try {
      const booking = await this.bookings.create(this.id(), seat.id, this.idempotencyKey);
      await this.router.navigate(['/mes-reservations', booking.id]);
    } catch (error) {
      this.bookingError.set(errorMessage(error, 'La réservation n’a pas abouti. Réessayez dans un instant.'));
      void this.refreshPlan();
    } finally {
      this.booking.set(false);
    }
  }

  protected signIn(action: 'login' | 'register'): void {
    void this.auth[action](this.router.url);
  }

  private async openPlan(matchId: number): Promise<void> {
    this.plan.set(null);
    this.planError.set(null);
    try {
      const plan = await this.seats.plan(matchId);
      if (matchId !== this.id()) return;
      this.plan.set(plan);
      this.restoreChoice(plan);
    } catch (error) {
      this.planError.set(hasStatus(error, 404)
        ? 'Le plan des places n’est pas encore prêt. Il s’affichera ici dès qu’il le sera.'
        : 'Le plan des places ne se charge pas pour le moment. Nouvel essai automatique dans quelques secondes.');
    }
  }

  // Au retour de la connexion, la place choisie est reprise si elle est toujours libre
  private restoreChoice(plan: SeatPlan): void {
    const wanted = Number(this.place());
    const section = plan.sections.find(item => item.seats.some(seat => seat.id === wanted));
    const free = plan.sections.find(item => item.seats.some(seat => seat.status === 'AVAILABLE'));
    this.section.set((section ?? free ?? plan.sections[0])?.sectionCode ?? null);
    const seat = section?.seats.find(item => item.id === wanted);
    if (seat?.status === 'AVAILABLE') this.chooseSeat(seat);
    else if (seat) this.loseSeat(seat);
  }

  private async refreshPlan(): Promise<void> {
    if (!this.plan()) return this.openPlan(this.id());
    const plan = await this.seats.plan(this.id());
    this.plan.set(plan);
    const chosen = this.seat();
    if (!chosen || this.booking()) return;
    const current = plan.sections.flatMap(section => section.seats).find(seat => seat.id === chosen.id);
    if (current?.status !== 'AVAILABLE') this.loseSeat(chosen);
  }

  private loseSeat(seat: Seat): void {
    this.chooseSeat(null);
    this.lostSeat.set(seat.label);
  }
}
