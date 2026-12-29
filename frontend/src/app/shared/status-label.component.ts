import { Component, input } from '@angular/core';

export type Tone = 'ok' | 'wait' | 'bad' | 'off';

export interface StatusLabel {
  text: string;
  tone: Tone;
}

/** Un état écrit en toutes lettres, avec une forme et une couleur : jamais la couleur seule. */
@Component({
  selector: 'app-status-label',
  template: `<span class="state state-{{ status().tone }}">{{ status().text }}</span>`,
})
export class StatusLabelComponent {
  readonly status = input.required<StatusLabel>();
}
