import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-admin-layout',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <div class="admin">
      <nav #nav class="admin-nav" aria-label="Administration">
        @for (group of groups; track group.title) {
          <div>
            <h2>{{ group.title }}</h2>
            @for (link of group.links; track link.path) {
              <a #item [routerLink]="link.path" routerLinkActive="is-active" [routerLinkActiveOptions]="{ exact: link.path === '/admin' }" (isActiveChange)="$event && show(nav, item)">{{ link.name }}</a>
            }
          </div>
        }
      </nav>
      <div class="admin-content"><router-outlet /></div>
    </div>
  `,
})
export class AdminLayoutComponent {
  /** Sur téléphone, le menu défile de gauche à droite : la page ouverte doit y rester visible. */
  protected show(nav: HTMLElement, item: HTMLElement): void {
    nav.scrollLeft = item.offsetLeft - nav.offsetLeft - (nav.clientWidth - item.offsetWidth) / 2;
  }

  protected readonly groups = [
    {
      title: 'Suivre',
      links: [
        { path: '/admin', name: 'Tableau de bord' },
        { path: '/admin/reservations', name: 'Réservations' },
        { path: '/admin/paiements', name: 'Paiements' },
        { path: '/admin/emails', name: 'E-mails' },
        { path: '/admin/rapports', name: 'Rapports de ventes' },
      ],
    },
    {
      title: 'Organiser',
      links: [
        { path: '/admin/matchs', name: 'Matchs' },
        { path: '/admin/stades', name: 'Stades' },
        { path: '/admin/utilisateurs', name: 'Utilisateurs' },
        { path: '/admin/billets', name: 'Contrôle des billets' },
      ],
    },
  ];
}
