import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { MoneyPipe } from '../shared/money.pipe';
import { StatusLabelComponent } from '../shared/status-label.component';
import { QrCodeComponent } from './qr-code.component';
import { TICKET_LABELS, Ticket } from './ticket.models';

/** Le billet, avec sa souche à présenter à l'entrée. */
@Component({
  selector: 'app-ticket-pass',
  imports: [DatePipe, MoneyPipe, QrCodeComponent, StatusLabelComponent],
  template: `
    @let item = ticket();
    <article class="pass" [class.is-used]="item.status !== 'VALID'">
      <div class="pass-main">
        <h3>{{ item.matchLabel }}</h3>
        <p>
          @if (item.kickoff) { {{ item.kickoff | date: "EEEE d MMMM yyyy 'à' HH:mm" }}<br> }
          {{ item.stadiumName }}
        </p>
        <dl class="facts">
          <div><dt>Place</dt><dd>{{ item.seatLabel }}</dd></div>
          @if (item.price !== null) { <div><dt>Prix payé</dt><dd>{{ item.price | money: item.currency }}</dd></div> }
          <div><dt>Émis le</dt><dd>{{ item.issuedAt | date: "d MMMM yyyy 'à' HH:mm" }}</dd></div>
        </dl>
        <app-status-label [status]="labels[item.status]" />
        @if (item.validatedAt) { <p class="hint">Entrée contrôlée le {{ item.validatedAt | date: "d MMMM 'à' HH:mm" }}</p> }
      </div>
      <div class="pass-stub">
        <app-qr-code [text]="item.qrCode" [label]="'QR code du billet ' + item.ticketCode" />
        <strong>{{ item.ticketCode }}</strong>
        <span class="hint">À présenter à l’entrée</span>
      </div>
    </article>
  `,
})
export class TicketPassComponent {
  readonly ticket = input.required<Ticket>();
  protected readonly labels = TICKET_LABELS;
}
