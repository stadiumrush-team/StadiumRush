import { Component, inject, input, output, signal } from '@angular/core';
import { TicketResponse } from './ticket.models';
import { TicketApiError, TicketService } from './ticket.service';

@Component({
  selector: 'app-ticket-steward',
  templateUrl: './ticket-steward.component.html',
})
export class TicketStewardComponent {
  private readonly ticketService = inject(TicketService);

  readonly knownTickets = input<TicketResponse[]>([]);
  readonly ticketValidated = output<TicketResponse>();

  readonly code = signal('');
  readonly submitting = signal(false);
  readonly validatedTicket = signal<TicketResponse | null>(null);
  readonly error = signal<string | null>(null);

  onSubmit(event: Event, rawCode: string): void {
    event.preventDefault();
    void this.validate(rawCode);
  }

  async validate(rawCode: string): Promise<void> {
    const trimmed = rawCode.trim();
    if (!trimmed) return;

    this.submitting.set(true);
    this.error.set(null);
    this.validatedTicket.set(null);

    try {
      const updated = await this.ticketService.validateTicket(trimmed);
      this.validatedTicket.set(updated);
      this.ticketValidated.emit(updated);
    } catch (err) {
      if (err instanceof TicketApiError && err.isOffline) {
        this.error.set('Ticket Service hors ligne : impossible de vérifier le billet.');
      } else {
        this.error.set(err instanceof Error ? err.message : 'Billet invalide.');
      }
    } finally {
      this.submitting.set(false);
    }
  }
}
