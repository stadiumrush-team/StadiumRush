import { Component, computed, input, output } from '@angular/core';

export interface StadiumBlock {
  code: string;
  category: string;
  total: number;
  free: number;
}

// Vue du ciel : un anneau de tribunes autour du terrain, une part par section selon son nombre de places
const CENTER = { x: 200, y: 140 };
const OUTER = { x: 194, y: 134 };
const INNER = { x: 124, y: 78 };
const GAP = 0.035;

function point(radius: { x: number; y: number }, angle: number): string {
  return `${(CENTER.x + radius.x * Math.cos(angle)).toFixed(1)} ${(CENTER.y + radius.y * Math.sin(angle)).toFixed(1)}`;
}

@Component({
  selector: 'app-stadium-map',
  template: `
    <svg class="stadium" viewBox="0 0 400 280" role="group" aria-label="Plan schématique du stade">
      <g class="pitch" aria-hidden="true">
        <rect x="122" y="92" width="156" height="96" rx="3" />
        <path d="M200 92v96M122 118h22v44h-22M278 118h-22v44h22" />
        <circle cx="200" cy="140" r="16" />
      </g>
      @for (block of shapes(); track block.code) {
        <g class="block" role="button" tabindex="0"
           [class.is-selected]="block.code === selected()" [class.is-full]="block.free === 0"
           [attr.aria-pressed]="block.code === selected()"
           [attr.aria-label]="'Section ' + block.code + ', ' + block.category + ', ' + block.free + ' places libres sur ' + block.total"
           (click)="choose.emit(block.code)" (keydown.enter)="choose.emit(block.code)"
           (keydown.space)="$event.preventDefault(); choose.emit(block.code)">
          <path [attr.d]="block.path" [style.--free]="block.free / block.total" />
          <text [attr.x]="block.x" [attr.y]="block.y">{{ block.code }}</text>
        </g>
      }
    </svg>
  `,
})
export class StadiumMapComponent {
  readonly blocks = input.required<StadiumBlock[]>();
  readonly selected = input<string | null>(null);
  readonly choose = output<string>();

  protected readonly shapes = computed(() => {
    const blocks = this.blocks();
    // Racine carrée : une petite section reste assez grande pour être touchée du doigt
    const weights = blocks.map(block => Math.sqrt(block.total));
    const sum = weights.reduce((total, weight) => total + weight, 0);
    // La première section est centrée en haut
    let start = -Math.PI / 2 - (weights[0] / sum) * Math.PI;
    return blocks.map((block, index) => {
      const size = (weights[index] / sum) * 2 * Math.PI;
      const gap = blocks.length > 1 ? GAP : 0.001;
      const from = start + gap;
      const to = start + size - gap;
      const large = to - from > Math.PI ? 1 : 0;
      const middle = start + size / 2;
      start += size;
      return {
        ...block,
        path: `M${point(OUTER, from)}A${OUTER.x} ${OUTER.y} 0 ${large} 1 ${point(OUTER, to)}`
          + `L${point(INNER, to)}A${INNER.x} ${INNER.y} 0 ${large} 0 ${point(INNER, from)}Z`,
        x: CENTER.x + ((OUTER.x + INNER.x) / 2) * Math.cos(middle),
        y: CENTER.y + ((OUTER.y + INNER.y) / 2) * Math.sin(middle),
      };
    });
  });
}
