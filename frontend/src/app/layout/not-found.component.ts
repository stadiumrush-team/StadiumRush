import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  template: `
    <section class="page page-narrow">
      <h1>Cette page n’existe pas</h1>
      <p class="lead-text">Le lien est peut-être ancien ou incomplet.</p>
      <a class="btn btn-primary" routerLink="/">Voir les matchs</a>
    </section>
  `,
})
export class NotFoundComponent {}
