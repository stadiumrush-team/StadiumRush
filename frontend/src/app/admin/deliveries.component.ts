import { DatePipe } from '@angular/common';
import { Component, computed, inject, resource, signal } from '@angular/core';
import { DELIVERY_LABELS, Delivery, DeliveryStatus, deliveryError } from '../notification/notification.models';
import { NotificationService } from '../notification/notification.service';
import { errorMessage } from '../shared/api-error';
import { pollWhileVisible } from '../shared/polling';
import { StatusLabelComponent } from '../shared/status-label.component';
import { ToastService } from '../shared/toast.service';
import { CustomerNameComponent } from '../user/customer-name.component';

const REFRESH_MS = 10000;

@Component({
  selector: 'app-deliveries',
  imports: [CustomerNameComponent, DatePipe, StatusLabelComponent],
  templateUrl: './deliveries.component.html',
})
export class DeliveriesComponent {
  private readonly service = inject(NotificationService);
  private readonly toasts = inject(ToastService);
  protected readonly labels = DELIVERY_LABELS;
  protected readonly errorText = deliveryError;
  protected readonly filters: { status: DeliveryStatus | null; name: string }[] = [
    { status: null, name: 'Tous' },
    { status: 'SENT', name: 'Envoyés' },
    { status: 'PENDING', name: 'En attente' },
    { status: 'FAILED', name: 'En échec' },
  ];

  protected readonly deliveries = resource({ loader: () => this.service.history() });
  protected readonly filter = signal<DeliveryStatus | null>(null);
  protected readonly shown = computed(() => (this.deliveries.hasValue() ? this.deliveries.value() : [])
    .filter(item => !this.filter() || item.status === this.filter()));

  protected readonly openTicket = signal<string | null>(null);
  protected readonly attempts = resource({
    params: () => this.openTicket() ?? undefined,
    loader: ({ params }) => this.service.attempts(params),
  });

  constructor() {
    pollWhileVisible(async () => { this.deliveries.reload(); }, REFRESH_MS);
  }

  protected toggle(ticketNumber: string): void {
    this.openTicket.update(open => (open === ticketNumber ? null : ticketNumber));
  }

  protected async retry(delivery: Delivery): Promise<void> {
    try {
      await this.service.retry(delivery.ticketNumber);
      this.toasts.success('Nouvel essai demandé, résultat dans quelques secondes.');
    } catch (error) {
      this.toasts.error(errorMessage(error, 'Le nouvel essai n’a pas pu partir.'));
    }
    this.deliveries.reload();
  }
}
