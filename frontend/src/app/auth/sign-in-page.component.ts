import { Component, computed, effect, inject, input } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-sign-in-page',
  imports: [RouterLink],
  template: `
    <section class="page page-narrow">
      @if (refus() === 'admin' && auth.isAuthenticated()) {
        <h1>Cette page est réservée aux administrateurs</h1>
        <p class="lead-text">Vous êtes connecté en tant que {{ auth.user()?.displayName }}, avec un compte client.</p>
        <a class="btn btn-primary" routerLink="/">Voir les matchs</a>
      } @else {
        <h1>Connectez-vous pour continuer</h1>
        <p class="lead-text">Vos réservations, vos paiements et vos billets sont rattachés à votre compte.</p>
        <div class="actions">
          <button type="button" class="btn btn-primary" (click)="auth.login(returnUrl())">Se connecter</button>
          <button type="button" class="btn btn-quiet" (click)="auth.register(returnUrl())">Créer un compte</button>
        </div>
      }
    </section>
  `,
})
export class SignInPageComponent {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly retour = input<string>();
  readonly refus = input<string>();

  // Une adresse du site seulement, jamais un autre domaine
  protected readonly returnUrl = computed(() => {
    const url = this.retour() ?? '/';
    return url.startsWith('/') && !url.startsWith('//') ? url : '/';
  });

  constructor() {
    // Déjà connecté (retour en arrière du navigateur, par exemple) : on continue directement
    effect(() => {
      if (this.auth.isAuthenticated() && !this.refus()) void this.router.navigateByUrl(this.returnUrl());
    });
  }
}
