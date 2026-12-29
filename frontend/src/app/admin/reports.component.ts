import { DatePipe } from '@angular/common';
import { Component, inject, resource, signal } from '@angular/core';
import { SalesReport, matchName } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { errorMessage } from '../shared/api-error';
import { MoneyPipe } from '../shared/money.pipe';
import { ToastService } from '../shared/toast.service';

@Component({
  selector: 'app-reports',
  imports: [DatePipe, MoneyPipe],
  templateUrl: './reports.component.html',
})
export class ReportsComponent {
  private readonly matches = inject(MatchService);
  private readonly toasts = inject(ToastService);
  protected readonly matchName = matchName;

  protected readonly running = signal(false);
  protected readonly openMatch = signal<number | null>(null);
  protected readonly rows = resource({
    loader: async () => {
      const published = (await this.matches.listForAdmin()).map(item => item.match).filter(match => match.status !== 'DRAFT');
      return Promise.all(published.map(async match => ({ match, reports: await this.matches.salesReports(match.id) })));
    },
  });

  protected async run(): Promise<void> {
    this.running.set(true);
    try {
      const result = await this.matches.runSalesReports();
      // « Job FAILED » : le traitement a démarré mais n'a pas pu lire les réservations
      if (result.includes('COMPLETED')) this.toasts.success('Rapports calculés pour tous les matchs publiés.');
      else this.toasts.error('Le calcul n’est pas allé au bout. Vérifiez que le service des réservations répond, puis relancez.');
    } catch (error) {
      this.toasts.error(errorMessage(error, 'Le calcul n’a pas pu démarrer. Réessayez dans un instant.'));
    } finally {
      this.running.set(false);
      this.rows.reload();
    }
  }

  /** Un rapport calculé avant l'ouverture des ventes ne couvre encore aucune période. */
  protected notStarted(report: SalesReport): boolean {
    return !report.periodStart || report.periodStart > report.periodEnd;
  }

  protected toggle(matchId: number): void {
    this.openMatch.update(open => (open === matchId ? null : matchId));
  }
}
