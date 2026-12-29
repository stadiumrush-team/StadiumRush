import { DatePipe } from '@angular/common';
import { Component, computed, inject, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { MoneyPipe } from '../shared/money.pipe';
import { StatusLabelComponent } from '../shared/status-label.component';
import { Match, SALE_LABELS, SaleState, saleState } from './match.models';
import { MatchService } from './match.service';

interface Fixture {
  match: Match;
  state: SaleState;
  from: { price: number; currency: string } | null;
}

const ORDER: Record<SaleState, number> = { open: 0, soon: 1, closed: 2, draft: 3 };

@Component({
  selector: 'app-match-list',
  imports: [DatePipe, MoneyPipe, RouterLink, StatusLabelComponent],
  templateUrl: './match-list.component.html',
})
export class MatchListComponent {
  private readonly matches = inject(MatchService);
  protected readonly auth = inject(AuthService);
  protected readonly labels = SALE_LABELS;

  protected readonly fixtures = resource({ loader: () => this.load() });
  /** À l'affiche : le prochain match en vente. */
  protected readonly featured = computed(() =>
    this.fixtures.hasValue() ? this.fixtures.value().find(fixture => fixture.state === 'open') : undefined);

  private async load(): Promise<Fixture[]> {
    const now = new Date();
    const upcoming = (await this.matches.list()).filter(match => new Date(match.kickoff) > now);
    const fixtures = await Promise.all(upcoming.map(async match => ({
      match,
      state: saleState(match, now),
      from: await this.lowestPrice(match.id),
    })));
    return fixtures.sort((a, b) =>
      ORDER[a.state] - ORDER[b.state] || a.match.kickoff.localeCompare(b.match.kickoff));
  }

  // Le match reste affiché même si ses tarifs ne se chargent pas
  private async lowestPrice(matchId: number): Promise<Fixture['from']> {
    const prices = await this.matches.prices(matchId).catch(() => []);
    return prices.length ? prices.reduce((low, item) => (item.price < low.price ? item : low)) : null;
  }
}
