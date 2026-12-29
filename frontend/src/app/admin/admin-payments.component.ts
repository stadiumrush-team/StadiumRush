import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, resource, signal } from '@angular/core';
import { PaymentScenario } from '../booking/booking.service';
import { PAYMENT_LABELS, PaymentStatus } from '../payment/payment.models';
import { PaymentService } from '../payment/payment.service';
import { errorMessage } from '../shared/api-error';
import { MoneyPipe } from '../shared/money.pipe';
import { StatusLabelComponent } from '../shared/status-label.component';
import { ToastService } from '../shared/toast.service';
import { CustomerNameComponent } from '../user/customer-name.component';

const FILTERS: { id: string; name: string; statuses: PaymentStatus[] }[] = [
  { id: 'all', name: 'Tous', statuses: [] },
  { id: 'accepted', name: 'Acceptés', statuses: ['SUCCEEDED'] },
  { id: 'waiting', name: 'En attente ou à vérifier', statuses: ['PENDING', 'TO_VERIFY'] },
  { id: 'failed', name: 'Refusés ou en panne', statuses: ['REFUSED', 'UNAVAILABLE'] },
];

const SCENARIOS: { id: PaymentScenario; name: string }[] = [
  { id: 'SUCCESS', name: 'Accepter les paiements' },
  { id: 'REFUSED', name: 'Refuser les paiements' },
  { id: 'SLOW', name: 'Répondre lentement (8 secondes)' },
  { id: 'FAILURE', name: 'Être en panne' },
];

@Component({
  selector: 'app-admin-payments',
  imports: [CustomerNameComponent, DatePipe, DecimalPipe, MoneyPipe, StatusLabelComponent],
  templateUrl: './admin-payments.component.html',
})
export class AdminPaymentsComponent {
  private readonly service = inject(PaymentService);
  private readonly toasts = inject(ToastService);
  protected readonly labels = PAYMENT_LABELS;
  protected readonly filters = FILTERS;
  protected readonly scenarios = SCENARIOS;

  protected readonly filter = signal(FILTERS[0]);
  protected readonly payments = resource({
    params: () => this.filter().statuses,
    loader: ({ params }) => this.service.listForAdmin(params),
  });
  protected readonly refunds = resource({ loader: () => this.service.refunds() });
  protected readonly scenario = resource({ loader: () => this.service.defaultScenario() });
  protected readonly openId = signal<string | null>(null);

  protected async changeScenario(value: string): Promise<void> {
    try {
      await this.service.setDefaultScenario(value as PaymentScenario);
      this.toasts.success('Réglage de la banque simulée enregistré.');
    } catch (error) {
      this.toasts.error(errorMessage(error, 'Le réglage n’a pas été enregistré.'));
    }
    this.scenario.reload();
  }

  protected toggle(id: string): void {
    this.openId.update(open => (open === id ? null : id));
  }

  protected reload(): void {
    this.payments.reload();
    this.refunds.reload();
  }
}
