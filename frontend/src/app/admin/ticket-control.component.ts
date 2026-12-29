import { DatePipe } from '@angular/common';
import { Component, ElementRef, OnDestroy, computed, inject, input, numberAttribute, resource, signal, viewChild } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import jsQR from 'jsqr';
import { matchName } from '../match/match.models';
import { MatchService } from '../match/match.service';
import { errorMessage, isUnavailable } from '../shared/api-error';
import { notBlank } from '../shared/form-errors';
import { StatusLabelComponent } from '../shared/status-label.component';
import { TICKET_LABELS, Ticket } from '../ticket/ticket.models';
import { TicketService } from '../ticket/ticket.service';
import { CustomerNameComponent } from '../user/customer-name.component';

interface Verdict {
  accepted: boolean;
  title: string;
  detail: string;
  userId: string | null;
}

const SCAN_EVERY_MS = 200;
const SAME_CODE_PAUSE_MS = 4000;
const MAX_IMAGE_SIDE = 1600;

@Component({
  selector: 'app-ticket-control',
  imports: [CustomerNameComponent, DatePipe, ReactiveFormsModule, StatusLabelComponent],
  templateUrl: './ticket-control.component.html',
})
export class TicketControlComponent implements OnDestroy {
  private readonly matches = inject(MatchService);
  private readonly tickets = inject(TicketService);
  private readonly router = inject(Router);
  protected readonly labels = TICKET_LABELS;
  protected readonly matchName = matchName;

  readonly match = input(null, { transform: (value: unknown) => numberAttribute(value, 0) || null });

  protected readonly matchList = resource({
    loader: async () => (await this.matches.listForAdmin()).map(item => item.match).filter(match => match.status !== 'DRAFT'),
  });
  /** Le match de l'adresse, sinon le prochain. */
  protected readonly current = computed(() => {
    if (!this.matchList.hasValue()) return null;
    const list = this.matchList.value();
    return list.find(match => match.id === this.match())
      ?? list.find(match => new Date(match.kickoff) > new Date()) ?? list[0] ?? null;
  });
  protected readonly issued = resource({
    params: () => this.current()?.id,
    loader: ({ params }) => this.tickets.forMatch(params),
  });
  protected readonly controlled = computed(() =>
    (this.issued.hasValue() ? this.issued.value() : []).filter(ticket => ticket.status === 'USED').length);

  protected readonly form = new FormGroup({
    code: new FormControl('', { nonNullable: true, validators: notBlank }),
  });
  protected readonly verdict = signal<Verdict | null>(null);
  protected readonly checking = signal(false);
  protected readonly cameraOn = signal(false);
  protected readonly cameraError = signal<string | null>(null);

  private readonly video = viewChild<ElementRef<HTMLVideoElement>>('video');
  private readonly canvas = document.createElement('canvas');
  private stream: MediaStream | null = null;
  private timer: ReturnType<typeof setTimeout> | undefined;
  private lastScan = { code: '', at: 0 };

  ngOnDestroy(): void {
    this.stopCamera();
  }

  protected chooseMatch(id: string): void {
    this.verdict.set(null);
    void this.router.navigate([], { queryParams: { match: id }, replaceUrl: true });
  }

  protected async submit(): Promise<void> {
    if (this.form.invalid) return;
    await this.check(this.form.getRawValue().code.trim());
    this.form.reset();
  }

  protected async toggleCamera(): Promise<void> {
    if (this.cameraOn()) return this.stopCamera();
    this.cameraError.set(null);
    try {
      this.stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      this.cameraOn.set(true);
      setTimeout(() => void this.startVideo());
    } catch {
      this.cameraError.set('La caméra n’est pas disponible ou l’accès est refusé. Choisissez une image du QR code, ou saisissez le numéro du billet.');
    }
  }

  protected async readImage(input: HTMLInputElement): Promise<void> {
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    const image = await createImageBitmap(file).catch(() => null);
    const scale = image ? Math.min(1, MAX_IMAGE_SIDE / Math.max(image.width, image.height)) : 1;
    const code = image && this.decode(image, Math.round(image.width * scale), Math.round(image.height * scale));
    if (code) await this.check(code);
    else this.verdict.set({ accepted: false, title: 'QR code illisible', detail: 'Aucun QR code trouvé dans cette image. Essayez avec une image plus nette.', userId: null });
  }

  private async startVideo(): Promise<void> {
    const video = this.video()?.nativeElement;
    if (!video || !this.stream) return;
    video.srcObject = this.stream;
    await video.play().catch(() => undefined);
    this.scan();
  }

  private scan(): void {
    const video = this.video()?.nativeElement;
    if (!video || !this.stream) return;
    if (video.videoWidth && !this.checking()) {
      const code = this.decode(video, video.videoWidth, video.videoHeight);
      // Le billet reste quelques secondes devant la caméra : il n'est envoyé qu'une fois
      const repeated = code === this.lastScan.code && Date.now() - this.lastScan.at < SAME_CODE_PAUSE_MS;
      if (code) this.lastScan = { code, at: Date.now() };
      if (code && !repeated) void this.check(code);
    }
    this.timer = setTimeout(() => this.scan(), SCAN_EVERY_MS);
  }

  private stopCamera(): void {
    clearTimeout(this.timer);
    this.stream?.getTracks().forEach(track => track.stop());
    this.stream = null;
    this.cameraOn.set(false);
  }

  private decode(source: CanvasImageSource, width: number, height: number): string | null {
    const context = this.canvas.getContext('2d', { willReadFrequently: true });
    if (!context || !width || !height) return null;
    this.canvas.width = width;
    this.canvas.height = height;
    context.drawImage(source, 0, 0, width, height);
    return jsQR(context.getImageData(0, 0, width, height).data, width, height)?.data || null;
  }

  private async check(code: string): Promise<void> {
    const match = this.current();
    if (!match || this.checking()) return;
    this.checking.set(true);
    try {
      const ticket = await this.tickets.validate(code, match.id);
      this.verdict.set({ accepted: true, title: 'Billet valide, laissez entrer', detail: `${ticket.seatLabel} (${ticket.ticketCode})`, userId: ticket.userId });
      this.issued.reload();
    } catch (error) {
      this.verdict.set({
        accepted: false,
        title: isUnavailable(error) ? 'Contrôle impossible pour le moment' : 'Billet refusé',
        detail: errorMessage(error, isUnavailable(error)
          ? 'Le service des billets ne répond pas. Aucun billet n’a été validé, réessayez.'
          : 'Ce code ne correspond à aucun billet.'),
        userId: null,
      });
    } finally {
      this.checking.set(false);
    }
  }

  protected sorted(tickets: Ticket[]): Ticket[] {
    return [...tickets].sort((a, b) => (b.validatedAt ?? '').localeCompare(a.validatedAt ?? '') || a.seatLabel.localeCompare(b.seatLabel));
  }
}
