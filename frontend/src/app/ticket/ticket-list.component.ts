import { Component, computed, inject, resource, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TicketPassComponent } from './ticket-pass.component';
import { TicketService } from './ticket.service';

@Component({
  selector: 'app-ticket-list',
  imports: [RouterLink, TicketPassComponent],
  template: `
    <section class="page">
      <div class="page-head">
        <h1>Mes billets</h1>
        <button type="button" class="btn btn-quiet" [disabled]="tickets.isLoading()" (click)="tickets.reload()">Actualiser</button>
      </div>

      @if (tickets.error()) {
        <div class="notice notice-bad" role="alert">
          Vos billets ne se chargent pas pour le moment. Ils restent valables.
          <button type="button" class="btn btn-quiet btn-sm" (click)="tickets.reload()">Réessayer</button>
        </div>
      } @else if (!tickets.hasValue()) {
        <p class="loading" role="status">Chargement de vos billets…</p>
      } @else if (tickets.value().length === 0) {
        <div class="empty">
          <h2>Vous n’avez pas encore de billet</h2>
          <p>Un billet apparaît ici dès que le paiement d’une réservation est accepté.</p>
          <a class="btn btn-primary" routerLink="/">Voir les matchs</a>
        </div>
      } @else {
        @if (valid().length) {
          <ul class="passes">
            @for (ticket of valid(); track ticket.id) {
              <li [class.print-target]="printing() === ticket.id">
                <app-ticket-pass [ticket]="ticket" />
                <button type="button" class="btn btn-quiet btn-sm" (click)="print(ticket.id)">Imprimer ce billet</button>
              </li>
            }
          </ul>
        }
        @if (others().length) {
          <h2 class="section-title">Billets utilisés ou annulés</h2>
          <ul class="passes">
            @for (ticket of others(); track ticket.id) { <li><app-ticket-pass [ticket]="ticket" /></li> }
          </ul>
        }
      }
    </section>
  `,
})
export class TicketListComponent {
  private readonly service = inject(TicketService);
  protected readonly tickets = resource({ loader: () => this.service.mine() });
  protected readonly valid = computed(() => this.all().filter(ticket => ticket.status === 'VALID'));
  protected readonly others = computed(() => this.all().filter(ticket => ticket.status !== 'VALID'));
  protected readonly printing = signal<string | null>(null);

  // Seul le billet choisi est imprimé (voir @media print dans styles.css)
  protected print(id: string): void {
    this.printing.set(id);
    setTimeout(() => {
      window.print();
      this.printing.set(null);
    });
  }

  private all() {
    return this.tickets.hasValue() ? this.tickets.value() : [];
  }
}
