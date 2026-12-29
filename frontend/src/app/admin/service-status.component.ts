import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, resource } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { StatusLabel, StatusLabelComponent } from '../shared/status-label.component';

interface ServiceCheck {
  name: string;
  role: string;
  url: string;
}

// Une petite lecture par service, à travers la Gateway
const SERVICES: ServiceCheck[] = [
  { name: 'match-service', role: 'Matchs, stades, tarifs, ventes et rapports', url: '/matches' },
  { name: 'seat-service', role: 'Plan des places, blocage pendant 5 minutes', url: '/seats/matches/0' },
  { name: 'booking-service', role: 'Réservations, de la place gardée à la confirmation', url: '/bookings/admin?size=1' },
  { name: 'payment-service', role: 'Paiements simulés, tentatives et remboursements', url: '/payments/admin/scenario' },
  { name: 'ticket-service', role: 'Billets, QR codes et contrôle à l’entrée', url: '/tickets/me' },
  { name: 'notification-service', role: 'E-mails de confirmation et nouveaux essais', url: '/notifications/health' },
  { name: 'Keycloak', role: 'Connexion, comptes et rôles', url: '/users/count' },
];

/** Montre à quoi sert chaque service et s'il répond. */
@Component({
  selector: 'app-service-status',
  imports: [StatusLabelComponent],
  template: `
    <div class="page-head">
      <h2 id="services-title">État des services</h2>
      <button type="button" class="btn btn-quiet btn-sm" [disabled]="checks.isLoading()" (click)="checks.reload()">Vérifier à nouveau</button>
    </div>
    <div class="table-wrap">
      <table class="data-table" aria-labelledby="services-title">
        <thead><tr><th>Service</th><th>À quoi il sert</th><th>État</th><th class="num">Réponse</th></tr></thead>
        <tbody>
          @for (service of services; track service.name; let index = $index) {
            @let check = checks.value()?.[index];
            <tr>
              <th scope="row">{{ service.name }}</th>
              <td data-label="Rôle">{{ service.role }}</td>
              <td data-label="État"><app-status-label [status]="check?.status ?? waiting" /></td>
              <td data-label="Réponse" class="num">{{ check?.ms ? check?.ms + ' ms' : '' }}</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class ServiceStatusComponent {
  private readonly http = inject(HttpClient);
  protected readonly services = SERVICES;
  protected readonly waiting: StatusLabel = { text: 'Vérification…', tone: 'off' };
  protected readonly checks = resource({ loader: () => Promise.all(SERVICES.map(service => this.check(service))) });

  private async check(service: ServiceCheck): Promise<{ status: StatusLabel; ms: number | null }> {
    const start = performance.now();
    try {
      await firstValueFrom(this.http.get(service.url));
    } catch (error) {
      // Une réponse 4xx vient bien du service : il est en marche
      if (!(error instanceof HttpErrorResponse) || error.status === 0 || error.status >= 500) {
        return { status: { text: 'Ne répond pas', tone: 'bad' }, ms: null };
      }
    }
    return { status: { text: 'En marche', tone: 'ok' }, ms: Math.max(1, Math.round(performance.now() - start)) };
  }
}
