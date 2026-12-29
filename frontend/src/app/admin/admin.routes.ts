import { Routes } from '@angular/router';
import { AdminLayoutComponent } from './admin-layout.component';

export const adminRoutes: Routes = [
  {
    path: '',
    component: AdminLayoutComponent,
    children: [
      {
        path: '',
        title: 'Tableau de bord | Administration StadiumRush',
        loadComponent: () => import('./dashboard.component').then(m => m.DashboardComponent),
      },
      {
        path: 'matchs',
        title: 'Matchs | Administration StadiumRush',
        loadComponent: () => import('./admin-matches.component').then(m => m.AdminMatchesComponent),
      },
      {
        path: 'matchs/nouveau',
        title: 'Nouveau match | Administration StadiumRush',
        loadComponent: () => import('./match-create.component').then(m => m.MatchCreateComponent),
      },
      {
        path: 'matchs/:id',
        title: 'Gérer un match | Administration StadiumRush',
        loadComponent: () => import('./match-edit.component').then(m => m.MatchEditComponent),
      },
      {
        path: 'stades',
        title: 'Stades | Administration StadiumRush',
        loadComponent: () => import('./stadiums.component').then(m => m.StadiumsComponent),
      },
      {
        path: 'reservations',
        title: 'Réservations | Administration StadiumRush',
        loadComponent: () => import('./admin-bookings.component').then(m => m.AdminBookingsComponent),
      },
      {
        path: 'paiements',
        title: 'Paiements | Administration StadiumRush',
        loadComponent: () => import('./admin-payments.component').then(m => m.AdminPaymentsComponent),
      },
      {
        path: 'billets',
        title: 'Contrôle des billets | Administration StadiumRush',
        loadComponent: () => import('./ticket-control.component').then(m => m.TicketControlComponent),
      },
      {
        path: 'emails',
        title: 'E-mails | Administration StadiumRush',
        loadComponent: () => import('./deliveries.component').then(m => m.DeliveriesComponent),
      },
      {
        path: 'rapports',
        title: 'Rapports de ventes | Administration StadiumRush',
        loadComponent: () => import('./reports.component').then(m => m.ReportsComponent),
      },
      {
        path: 'utilisateurs',
        title: 'Utilisateurs | Administration StadiumRush',
        loadComponent: () => import('./users.component').then(m => m.UsersComponent),
      },
    ],
  },
];
