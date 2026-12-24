import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { TICKET_STATUS_META, TicketResponse, TicketStatus } from './ticket.models';
import { TicketApiError, TicketService } from './ticket.service';

@Component({
  selector: 'app-ticket-list',
  imports: [DatePipe],
  templateUrl: './ticket-list.component.html',
})
export class TicketListComponent implements OnInit {
  private readonly ticketService = inject(TicketService);

  readonly localTickets = input<TicketResponse[]>([]);
  readonly ticketsLoaded = output<TicketResponse[]>();
  readonly browseMatchesRequested = output<void>();

  private readonly remoteTickets = signal<TicketResponse[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly copiedQr = signal<string | null>(null);
  private readonly euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });

  readonly tickets = computed(() => {
    const byReservation = new Map<string, TicketResponse>();
    for (const ticket of this.remoteTickets()) {
      byReservation.set(ticket.reservationId, ticket);
    }
    for (const ticket of this.localTickets()) {
      if (!byReservation.has(ticket.reservationId)) {
        byReservation.set(ticket.reservationId, ticket);
      }
    }
    return Array.from(byReservation.values());
  });

  ngOnInit(): void {
    void this.refresh();
  }

  async refresh(): Promise<void> {
    this.loading.set(true);
    this.error.set(null);
    try {
      const list = await this.ticketService.getMyTickets();
      this.remoteTickets.set(list);
      this.ticketsLoaded.emit(list);
    } catch (err) {
      if (err instanceof TicketApiError && err.isOffline) {
        if (this.localTickets().length === 0) {
          this.error.set('Ticket Service hors ligne : aucun billet local disponible.');
        } else {
          this.error.set('Ticket Service hors ligne : affichage des billets de la session.');
        }
      } else {
        this.error.set(err instanceof Error ? err.message : 'Erreur lors du chargement des billets.');
      }
    } finally {
      this.loading.set(false);
    }
  }

  statusMeta(status: TicketStatus) {
    return TICKET_STATUS_META[status] ?? TICKET_STATUS_META.VALID;
  }

  formatPrice(amount: number): string {
    return this.euros.format(amount);
  }

  async copyQr(qrCode: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(qrCode);
      this.copiedQr.set(qrCode);
      setTimeout(() => {
        if (this.copiedQr() === qrCode) {
          this.copiedQr.set(null);
        }
      }, 2000);
    } catch {
      this.copiedQr.set(null);
    }
  }
}
