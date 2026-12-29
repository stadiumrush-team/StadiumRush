import { Injectable, signal } from '@angular/core';

export interface ConfirmQuestion {
  title: string;
  text: string;
  action: string;
  danger?: boolean;
}

/** Demande une confirmation avant une action importante. */
@Injectable({ providedIn: 'root' })
export class ConfirmService {
  private answer: ((confirmed: boolean) => void) | null = null;
  readonly question = signal<ConfirmQuestion | null>(null);

  ask(question: ConfirmQuestion): Promise<boolean> {
    this.reply(false);
    this.question.set(question);
    return new Promise(resolve => (this.answer = resolve));
  }

  reply(confirmed: boolean): void {
    this.answer?.(confirmed);
    this.answer = null;
    this.question.set(null);
  }
}
