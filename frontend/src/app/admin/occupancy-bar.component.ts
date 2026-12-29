import { Component, computed, input } from '@angular/core';
import { Occupancy } from '../seat/seat.models';

/** Places vendues, réservées et libres d'un match, sur une seule barre. Les nombres sont toujours écrits à côté. */
@Component({
  selector: 'app-occupancy-bar',
  template: `
    @if (occupancy(); as seats) {
      <span class="occupancy" role="img" [attr.aria-label]="label()" [title]="label()">
        @if (seats.sold) { <span class="occupancy-sold" [style.flex-grow]="seats.sold"></span> }
        @if (seats.locked) { <span class="occupancy-locked" [style.flex-grow]="seats.locked"></span> }
        @if (seats.available) { <span class="occupancy-free" [style.flex-grow]="seats.available"></span> }
      </span>
    } @else {
      <span class="hint">Places pas encore créées</span>
    }
  `,
})
export class OccupancyBarComponent {
  readonly occupancy = input.required<Occupancy | null>();
  protected readonly label = computed(() => {
    const seats = this.occupancy();
    return seats ? `${seats.sold} vendues, ${seats.locked} réservées pour l’instant, ${seats.available} libres` : '';
  });
}
