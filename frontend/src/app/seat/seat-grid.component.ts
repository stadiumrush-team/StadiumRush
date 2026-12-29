import { Component, computed, input, output } from '@angular/core';
import { SEAT_LABELS, Seat } from './seat.models';

/** Les places d'une section, rang par rang. Sans sélection possible en lecture seule. */
@Component({
  selector: 'app-seat-grid',
  template: `
    <div class="seat-scroll">
      <div class="seat-rows" role="group" aria-label="Places de la section">
        @for (row of rows(); track row.label) {
          <div class="seat-row">
            <span class="seat-row-label">{{ row.label }}</span>
            @for (seat of row.seats; track seat.id) {
              @let isSelected = seat.id === selectedId();
              <button type="button" class="seat seat-{{ seat.status.toLowerCase() }}" [class.is-selected]="isSelected"
                      [disabled]="readOnly() || seat.status !== 'AVAILABLE'" [attr.aria-pressed]="isSelected"
                      [attr.aria-label]="'Rang ' + row.label + ', place ' + seat.seatNumber + ', ' + (isSelected ? 'sélectionnée' : labels[seat.status])"
                      [title]="'Rang ' + row.label + ', place ' + seat.seatNumber + ' : ' + labels[seat.status]"
                      (click)="choose.emit(seat)">{{ seat.seatNumber }}</button>
            }
          </div>
        }
      </div>
    </div>
    <ul class="seat-legend">
      <li><span class="seat seat-available" aria-hidden="true"></span>Libre</li>
      @if (!readOnly()) { <li><span class="seat is-selected" aria-hidden="true"></span>Votre choix</li> }
      <li><span class="seat seat-locked" aria-hidden="true"></span>Réservée pour l’instant</li>
      <li><span class="seat seat-sold" aria-hidden="true"></span>Vendue</li>
    </ul>
  `,
})
export class SeatGridComponent {
  readonly seats = input.required<Seat[]>();
  readonly selectedId = input<number | null>(null);
  readonly readOnly = input(false);
  readonly choose = output<Seat>();
  protected readonly labels = SEAT_LABELS;

  protected readonly rows = computed(() => {
    const rows = new Map<string, Seat[]>();
    for (const seat of this.seats()) {
      const row = rows.get(seat.rowLabel);
      if (row) row.push(seat);
      else rows.set(seat.rowLabel, [seat]);
    }
    // Rang Z avant AA : l'ordre du stade, pas l'ordre alphabétique
    return [...rows].map(([label, seats]) => ({ label, seats }))
      .sort((a, b) => a.label.length - b.label.length || a.label.localeCompare(b.label));
  });
}
