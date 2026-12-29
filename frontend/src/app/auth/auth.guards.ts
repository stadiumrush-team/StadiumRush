import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { AuthService } from './auth.service';

// Les écrans sont protégés ici pour l'affichage. Les droits réels sont vérifiés par chaque service.

/** Espace client : un compte est demandé. Un administrateur ne réserve pas, il est envoyé vers son espace. */
export const clientGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.ready();
  if (!auth.isAuthenticated()) return signIn(router, state.url);
  return auth.isAdmin() ? router.createUrlTree(['/admin']) : true;
};

/** Espace administrateur. */
export const adminGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.ready();
  if (!auth.isAuthenticated()) return signIn(router, state.url);
  return auth.isAdmin() ? true : router.createUrlTree(['/connexion'], { queryParams: { refus: 'admin' } });
};

/** Accueil : un administrateur qui vient de se connecter arrive dans son espace. */
export const homeGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.takeFreshLogin() && auth.isAdmin() ? inject(Router).createUrlTree(['/admin']) : true;
};

function signIn(router: Router, url: string): UrlTree {
  return router.createUrlTree(['/connexion'], { queryParams: { retour: url } });
}
