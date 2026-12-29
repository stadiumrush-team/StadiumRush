import { Injectable, signal } from '@angular/core';

export interface Toast {
  id: number;
  text: string;
  tone: 'ok' | 'bad';
}

/** Court message affiché après une action. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  readonly toasts = signal<Toast[]>([]);

  success(text: string): void {
    this.show(text, 'ok', 5000);
  }

  error(text: string): void {
    this.show(text, 'bad', 9000);
  }

  dismiss(id: number): void {
    this.toasts.update(list => list.filter(toast => toast.id !== id));
  }

  private show(text: string, tone: Toast['tone'], durationMs: number): void {
    const id = this.nextId++;
    this.toasts.update(list => [...list, { id, text, tone }]);
    setTimeout(() => this.dismiss(id), durationMs);
  }
}
