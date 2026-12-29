import { DatePipe } from '@angular/common';
import { Component, inject, resource } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminMatch, SALE_LABELS, matchName, saleState } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { StatusLabelComponent } from '../shared/status-label.component';

@Component({
  selector: 'app-admin-matches',
  imports: [DatePipe, RouterLink, StatusLabelComponent],
  template: `
    <div class="page-head">
      <h1 id="matches-title">Matchs</h1>
      <a class="btn btn-primary" routerLink="/admin/matchs/nouveau">Créer un match</a>
    </div>
    @if (matches.error()) {
      <div class="notice notice-bad" role="alert">
        Les matchs ne se chargent pas pour le moment.
        <button type="button" class="btn btn-quiet btn-sm" (click)="matches.reload()">Réessayer</button>
      </div>
    } @else if (!matches.hasValue()) {
      <p class="loading" role="status">Chargement des matchs…</p>
    } @else {
      <div class="table-wrap">
        <table class="data-table" aria-labelledby="matches-title">
          <thead><tr><th>Match</th><th>Stade</th><th>Période de vente</th><th>État</th><th class="num">Tarifs</th><th><span class="visually-hidden">Action</span></th></tr></thead>
          <tbody>
            @for (item of matches.value(); track item.match.id) {
              @let match = item.match;
              <tr>
                <th scope="row">{{ matchName(match) }} <small>{{ match.kickoff | date: "EEEE d MMMM yyyy, HH:mm" }}</small></th>
                <td data-label="Stade">{{ match.stadiumName }} <small>{{ match.city }}</small></td>
                <td data-label="Période de vente">
                  @if (match.salesOpenAt) { {{ match.salesOpenAt | date: 'd MMM, HH:mm' }} <small>au {{ match.salesCloseAt | date: 'd MMM, HH:mm' }}</small> }
                  @else { À définir }
                </td>
                <td data-label="État"><app-status-label [status]="sale(item)" /></td>
                <td data-label="Tarifs" class="num">{{ priced(item) }} sur {{ item.sections.length }}</td>
                <td class="cell-action"><a class="btn btn-quiet btn-sm" [routerLink]="['/admin/matchs', match.id]" [attr.aria-label]="'Gérer ' + matchName(match)">Gérer</a></td>
              </tr>
            } @empty {
              <tr><td colspan="6">Aucun match pour l’instant. Créez le premier avec le bouton ci-dessus.</td></tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class AdminMatchesComponent {
  private readonly service = inject(MatchService);
  protected readonly matchName = matchName;
  protected readonly matches = resource({ loader: () => this.service.listForAdmin() });

  protected sale(item: AdminMatch) {
    return SALE_LABELS[saleState(item.match)];
  }

  protected priced(item: AdminMatch): number {
    return item.sections.filter(section => section.price !== null).length;
  }
}
