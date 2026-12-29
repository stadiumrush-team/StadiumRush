import { Component, ElementRef, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-account-menu',
  templateUrl: './account-menu.component.html',
  host: {
    '(document:click)': 'closeFromOutside($event)',
    '(keydown.escape)': 'closeWithKeyboard()',
  },
})
export class AccountMenuComponent {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);
  protected readonly open = signal(false);

  protected login(): void {
    void this.auth.login(this.currentUrl());
  }

  protected register(): void {
    void this.auth.register(this.currentUrl());
  }

  // Depuis la page de connexion, on revient à la page demandée au départ
  private currentUrl(): string {
    const tree = this.router.parseUrl(this.router.url);
    return tree.queryParams['retour'] ?? (this.router.url.startsWith('/connexion') ? '/' : this.router.url);
  }

  protected closeFromOutside(event: Event): void {
    if (!this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
  }

  protected closeWithKeyboard(): void {
    if (!this.open()) return;
    this.open.set(false);
    this.host.nativeElement.querySelector<HTMLButtonElement>('.account-trigger')?.focus();
  }
}
