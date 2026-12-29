import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Delivery, DeliveryAttempt } from './notification.models';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);

  mine(): Promise<Delivery[]> {
    return firstValueFrom(this.http.get<Delivery[]>('/notifications/me'));
  }

  // ===== Administrateur =====

  history(): Promise<Delivery[]> {
    return firstValueFrom(this.http.get<Delivery[]>('/notifications/admin'));
  }

  attempts(ticketNumber: string): Promise<DeliveryAttempt[]> {
    return firstValueFrom(this.http.get<DeliveryAttempt[]>(`/notifications/admin/${encodeURIComponent(ticketNumber)}/attempts`));
  }

  retry(ticketNumber: string): Promise<unknown> {
    return firstValueFrom(this.http.post(`/notifications/admin/${encodeURIComponent(ticketNumber)}/retry`, null));
  }
}
