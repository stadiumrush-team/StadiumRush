import { Component, ElementRef, effect, inject, viewChild } from '@angular/core';
import { ConfirmService } from './confirm.service';

@Component({
  selector: 'app-confirm-dialog',
  template: `
    <dialog #dialog class="confirm" aria-labelledby="confirm-title" (cancel)="confirm.reply(false)">
      @if (confirm.question(); as question) {
        <h2 id="confirm-title">{{ question.title }}</h2>
        <p>{{ question.text }}</p>
        <div class="actions">
          <button type="button" class="btn" [class.btn-danger]="question.danger" [class.btn-primary]="!question.danger" (click)="confirm.reply(true)">
            {{ question.action }}
          </button>
          <button type="button" class="btn btn-quiet" (click)="confirm.reply(false)">Annuler</button>
        </div>
      }
    </dialog>
  `,
})
export class ConfirmDialogComponent {
  protected readonly confirm = inject(ConfirmService);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const element = this.dialog().nativeElement;
      if (this.confirm.question()) element.showModal();
      else if (element.open) element.close();
    });
  }
}
