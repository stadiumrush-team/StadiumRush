import { Routes } from '@angular/router';
import { adminGuard, clientGuard, homeGuard } from './auth/auth.guards';

export const routes: Routes = [
  {
    path: '',
    title: 'StadiumRush, vos places pour le prochain match',
    canActivate: [homeGuard],
    loadComponent: () => import('./match/match-list.component').then(m => m.MatchListComponent),
  },
  {
    path: 'matchs/:id',
    title: 'Choisir une place | StadiumRush',
    loadComponent: () => import('./match/match-page.component').then(m => m.MatchPageComponent),
  },
  {
    path: 'connexion',
    title: 'Connexion | StadiumRush',
    loadComponent: () => import('./auth/sign-in-page.component').then(m => m.SignInPageComponent),
  },
  {
    path: 'mes-reservations',
    title: 'Mes réservations | StadiumRush',
    canActivate: [clientGuard],
    loadComponent: () => import('./booking/booking-list.component').then(m => m.BookingListComponent),
  },
  {
    path: 'mes-reservations/:id',
    title: 'Ma réservation | StadiumRush',
    canActivate: [clientGuard],
    loadComponent: () => import('./booking/booking-page.component').then(m => m.BookingPageComponent),
  },
  {
    path: 'mes-billets',
    title: 'Mes billets | StadiumRush',
    canActivate: [clientGuard],
    loadComponent: () => import('./ticket/ticket-list.component').then(m => m.TicketListComponent),
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadChildren: () => import('./admin/admin.routes').then(m => m.adminRoutes),
  },
  {
    path: '**',
    title: 'Page introuvable | StadiumRush',
    loadComponent: () => import('./layout/not-found.component').then(m => m.NotFoundComponent),
  },
];
