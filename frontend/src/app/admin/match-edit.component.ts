import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, numberAttribute, resource, signal, untracked } from '@angular/core';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminMatch, SALE_LABELS, matchName, saleState } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { SeatGridComponent } from '../seat/seat-grid.component';
import { SeatPlan } from '../seat/seat.models';
import { SeatService } from '../seat/seat.service';
import { StadiumMapComponent } from '../seat/stadium-map.component';
import { errorMessage, hasStatus } from '../shared/api-error';
import { ConfirmService } from '../shared/confirm.service';
import { fieldError, inFuture, notBlank, toDateTimeInput } from '../shared/form-errors';
import { pollWhileVisible } from '../shared/polling';
import { StatusLabelComponent } from '../shared/status-label.component';
import { ToastService } from '../shared/toast.service';

const PLAN_REFRESH_MS = 5000;

const text = () => new FormControl('', { nonNullable: true, validators: [notBlank, Validators.maxLength(100)] });
const date = () => new FormControl('', { nonNullable: true, validators: [Validators.required] });

@Component({
  selector: 'app-match-edit',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, SeatGridComponent, StadiumMapComponent, StatusLabelComponent],
  templateUrl: './match-edit.component.html',
})
export class MatchEditComponent {
  private readonly matches = inject(MatchService);
  private readonly seats = inject(SeatService);
  private readonly toasts = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  protected readonly fieldError = fieldError;
  protected readonly matchName = matchName;

  readonly id = input.required({ transform: numberAttribute });

  protected readonly details = resource({
    params: () => this.id(),
    loader: ({ params }) => this.matches.getForAdmin(params),
  });
  protected readonly notFound = computed(() => hasStatus(this.details.error(), 404));
  protected readonly sale = computed(() => {
    const state = this.details.hasValue() ? saleState(this.details.value().match) : 'draft';
    return { state, label: SALE_LABELS[state] };
  });
  /** Une action à la fois : son nom désactive les autres boutons. */
  protected readonly busy = signal<string | null>(null);

  protected readonly matchForm = new FormGroup({
    homeTeam: text(),
    awayTeam: text(),
    kickoff: new FormControl('', { nonNullable: true, validators: [Validators.required, inFuture] }),
  });
  private readonly prices = new FormArray<FormControl<number | null>>([]);
  protected readonly priceForm = new FormGroup({ prices: this.prices });
  protected readonly periodForm = new FormGroup({ openAt: date(), closeAt: date() }, {
    validators: group => this.checkPeriod(group.value),
  });

  /** Ce qui manque avant de pouvoir ouvrir les ventes. */
  protected readonly checklist = computed(() => {
    if (!this.details.hasValue()) return [];
    const { match, sections } = this.details.value();
    return [
      { done: sections.every(section => section.price !== null), text: 'Un tarif pour chaque section' },
      { done: !!match.salesOpenAt && !!match.salesCloseAt, text: 'Une période de vente' },
      { done: !!this.plan(), text: 'Les places créées par le service des places' },
    ];
  });
  protected readonly readyToOpen = computed(() => this.checklist().every(item => item.done));

  protected readonly plan = signal<SeatPlan | null>(null);
  protected readonly planMissing = signal(false);
  protected readonly section = signal<string | null>(null);
  protected readonly blocks = computed(() => {
    const sections = this.details.hasValue() ? this.details.value().sections : [];
    return (this.plan()?.sections ?? []).map(({ sectionCode, seats }) => ({
      code: sectionCode,
      category: sections.find(item => item.code === sectionCode)?.category ?? 'Section',
      total: seats.length,
      free: seats.filter(seat => seat.status === 'AVAILABLE').length,
      locked: seats.filter(seat => seat.status === 'LOCKED').length,
      sold: seats.filter(seat => seat.status === 'SOLD').length,
    }));
  });
  protected readonly sectionSeats = computed(() =>
    this.plan()?.sections.find(item => item.sectionCode === this.section())?.seats ?? []);

  constructor() {
    effect(() => {
      const id = this.id();
      untracked(() => void this.loadPlan(id));
    });
    effect(() => {
      if (this.details.hasValue()) this.fillForms(this.details.value());
    });
    pollWhileVisible(() => this.loadPlan(this.id()), PLAN_REFRESH_MS);
  }

  protected saveMatch(): Promise<void> {
    return this.save('match', this.matchForm, 'Match enregistré.', () => {
      const { homeTeam, awayTeam, kickoff } = this.matchForm.getRawValue();
      return this.matches.update(this.id(), { homeTeam: homeTeam.trim(), awayTeam: awayTeam.trim(), kickoff });
    });
  }

  protected savePrices(): Promise<void> {
    return this.save('prices', this.priceForm, 'Tarifs enregistrés.', async () => {
      const sections = this.details.value()!.sections;
      for (const [index, control] of this.prices.controls.entries()) {
        if (control.value !== null && control.value !== sections[index].price) {
          await this.matches.setPrice(this.id(), sections[index].sectionId, control.value);
        }
      }
    });
  }

  protected savePeriod(): Promise<void> {
    return this.save('period', this.periodForm, 'Période de vente enregistrée.', () => {
      const { openAt, closeAt } = this.periodForm.getRawValue();
      return this.matches.setSalesPeriod(this.id(), openAt, closeAt);
    });
  }

  protected openSales(): Promise<void> {
    return this.run('sales', 'Ventes ouvertes.', () => this.matches.openSales(this.id()));
  }

  protected async closeSales(): Promise<void> {
    const confirmed = await this.confirm.ask({
      title: 'Fermer les ventes ?',
      text: 'Plus personne ne pourra réserver. Les places déjà gardées pourront encore être payées. Vous pourrez rouvrir les ventes.',
      action: 'Fermer les ventes',
      danger: true,
    });
    if (confirmed) await this.run('sales', 'Ventes fermées.', () => this.matches.closeSales(this.id()));
  }

  protected prepareSeats(): Promise<void> {
    return this.run('seats', 'Places créées.', async () => {
      await this.seats.prepare(this.id(), this.details.value()!.sections);
      await this.loadPlan(this.id());
    });
  }

  private async save(name: string, form: FormGroup, done: string, action: () => Promise<unknown>): Promise<void> {
    form.markAllAsTouched();
    if (form.valid) await this.run(name, done, action);
  }

  private async run(name: string, done: string, action: () => Promise<unknown>): Promise<void> {
    if (this.busy()) return;
    this.busy.set(name);
    try {
      await action();
      this.toasts.success(done);
    } catch (error) {
      this.toasts.error(errorMessage(error, 'L’enregistrement n’a pas abouti. Réessayez dans un instant.'));
    } finally {
      this.busy.set(null);
      this.details.reload();
    }
  }

  // Un champ en cours de modification garde sa saisie quand un autre bloc est enregistré
  private fillForms({ match, sections }: AdminMatch): void {
    if (!this.matchForm.dirty || this.savedAs(match)) {
      this.matchForm.reset({ homeTeam: match.homeTeam, awayTeam: match.awayTeam, kickoff: toDateTimeInput(match.kickoff) });
    }
    if (match.status === 'DRAFT') this.matchForm.enable();
    else this.matchForm.disable();

    if (this.prices.length !== sections.length) {
      this.prices.clear();
      sections.forEach(section => this.prices.push(
        new FormControl(section.price, [Validators.required, Validators.min(1), Validators.max(100000)])));
    }
    if (!this.periodForm.dirty || match.salesOpenAt) {
      const { openAt, closeAt } = this.periodForm.getRawValue();
      const saved = { openAt: toDateTimeInput(match.salesOpenAt), closeAt: toDateTimeInput(match.salesCloseAt) };
      if (!this.periodForm.dirty || (openAt === saved.openAt && closeAt === saved.closeAt)) this.periodForm.reset(saved);
    }
  }

  private savedAs(match: AdminMatch['match']): boolean {
    const form = this.matchForm.getRawValue();
    return form.homeTeam.trim() === match.homeTeam && form.awayTeam.trim() === match.awayTeam
      && form.kickoff === toDateTimeInput(match.kickoff);
  }

  private checkPeriod({ openAt, closeAt }: { openAt?: string; closeAt?: string }): ValidationErrors | null {
    if (!openAt || !closeAt) return null;
    if (openAt >= closeAt) return { message: 'La fermeture doit être après l’ouverture.' };
    const kickoff = this.details.hasValue() ? toDateTimeInput(this.details.value().match.kickoff) : '';
    return kickoff && closeAt > kickoff ? { message: 'Les ventes doivent fermer avant le coup d’envoi.' } : null;
  }

  private async loadPlan(matchId: number): Promise<void> {
    try {
      const plan = await this.seats.plan(matchId);
      this.plan.set(plan);
      this.planMissing.set(false);
      this.section.update(code => code ?? plan.sections[0]?.sectionCode ?? null);
    } catch (error) {
      this.planMissing.set(hasStatus(error, 404));
    }
  }
}
