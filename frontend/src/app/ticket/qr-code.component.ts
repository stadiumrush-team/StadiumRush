import { Component, computed, input } from '@angular/core';
import qrcode from 'qrcode-generator';

const MARGIN = 3;

/** Dessine un QR code en SVG, net à l'écran comme à l'impression. */
@Component({
  selector: 'app-qr-code',
  template: `
    <svg class="qr" [attr.viewBox]="'0 0 ' + code().size + ' ' + code().size" shape-rendering="crispEdges" role="img" [attr.aria-label]="label()">
      <rect width="100%" height="100%" fill="#fff" />
      <path [attr.d]="code().path" fill="#000" />
    </svg>
  `,
})
export class QrCodeComponent {
  readonly text = input.required<string>();
  readonly label = input('QR code du billet');

  protected readonly code = computed(() => {
    const qr = qrcode(0, 'M');
    qr.addData(this.text());
    qr.make();
    const count = qr.getModuleCount();
    let path = '';
    for (let row = 0; row < count; row++) {
      for (let column = 0; column < count; column++) {
        if (qr.isDark(row, column)) path += `M${column + MARGIN} ${row + MARGIN}h1v1h-1z`;
      }
    }
    return { path, size: count + 2 * MARGIN };
  });
}
