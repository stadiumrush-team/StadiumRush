import { Component, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AccountMenuComponent } from './auth/account-menu.component';
import { AuthService } from './auth/auth.service';
import { ConfirmDialogComponent } from './shared/confirm-dialog.component';
import { ToastService } from './shared/toast.service';

@Component({
  selector: 'app-root',
  imports: [AccountMenuComponent, ConfirmDialogComponent, RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './app.component.html',
})
export class AppComponent {
  protected readonly auth = inject(AuthService);
  protected readonly toasts = inject(ToastService);
  protected readonly router = inject(Router);
  protected readonly menuOpen = signal(false);
  /** Faux jusqu'au premier écran : la session est peut-être encore en cours de vérification. */
  protected readonly ready = signal(false);

  constructor() {
    this.router.events.subscribe(event => {
      if (event instanceof NavigationEnd) this.menuOpen.set(false);
    });
  }
}
