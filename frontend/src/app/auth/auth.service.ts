import { Injectable, computed, signal } from '@angular/core';
import Keycloak, { KeycloakTokenParsed } from 'keycloak-js';
import { AUTH_CONFIG } from './auth.config';
import { AuthStatus, AuthUser, Role } from './auth.models';

const PROBE_TIMEOUT_MS = 4000;
const MIN_TOKEN_VALIDITY_SECONDS = 30;

interface ProfileClaims extends KeycloakTokenParsed {
  name?: string;
  given_name?: string;
  family_name?: string;
  preferred_username?: string;
  email?: string;
}

function toUser(claims: ProfileClaims): AuthUser {
  const username = claims.preferred_username ?? '';
  const displayName = claims.name?.trim() || username || 'Mon compte';
  const initials = [claims.given_name, claims.family_name]
    .map(part => part?.trim().charAt(0) ?? '')
    .join('');
  return {
    id: claims.sub ?? '',
    username,
    displayName,
    email: claims.email ?? null,
    initials: (initials || displayName.charAt(0)).toUpperCase(),
    roles: claims.realm_access?.roles ?? [],
  };
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private keycloak: Keycloak | null = null;
  private startup: Promise<void> | null = null;
  private freshLogin = false;

  readonly status = signal<AuthStatus>('loading');
  readonly user = signal<AuthUser | null>(null);
  readonly sessionExpired = signal(false);
  readonly loginError = signal<string | null>(null);
  readonly isAuthenticated = computed(() => this.status() === 'authenticated');
  readonly isAdmin = computed(() => this.hasRole('ADMIN'));

  /** Retrouve une session Keycloak existante. Se termine toujours, même si Keycloak est arrêté. */
  ready(): Promise<void> {
    return (this.startup ??= this.connect());
  }

  hasRole(role: Role): boolean {
    return this.user()?.roles.includes(role) ?? false;
  }

  /** Ouvre la page de connexion, puis revient à l'adresse donnée du site. */
  login(returnTo = '/'): Promise<void> {
    return this.redirectToKeycloak('login', returnTo);
  }

  register(returnTo = '/'): Promise<void> {
    return this.redirectToKeycloak('register', returnTo);
  }

  async logout(): Promise<void> {
    await this.keycloak?.logout({ redirectUri: `${location.origin}/` });
  }

  /** Vrai une seule fois, juste après le retour de la page de connexion. */
  takeFreshLogin(): boolean {
    const fresh = this.freshLogin;
    this.freshLogin = false;
    return fresh;
  }

  /** Jeton d'accès valide pour appeler l'API, renouvelé s'il va expirer. Null sans session. */
  async getToken(): Promise<string | null> {
    await this.ready();
    const keycloak = this.keycloak;
    if (!keycloak?.authenticated) return null;
    try {
      await keycloak.updateToken(MIN_TOKEN_VALIDITY_SECONDS);
    } catch {
      // Session refusée par Keycloak : onAuthLogout a déjà vidé le jeton.
      // Simple coupure réseau : on garde le jeton actuel, l'API tranchera.
    }
    return keycloak.token ?? null;
  }

  /** L'API a refusé le jeton : la session n'est plus utilisable. */
  endSession(): void {
    if (this.isAuthenticated()) this.keycloak?.clearToken();
  }

  private async connect(): Promise<void> {
    this.status.set('loading');
    if (!(await this.isKeycloakReachable())) {
      this.status.set('unavailable');
      return;
    }
    const keycloak = new Keycloak(AUTH_CONFIG);
    keycloak.onAuthLogout = () => {
      this.user.set(null);
      this.status.set('anonymous');
      this.sessionExpired.set(true);
    };
    const backFromKeycloak = location.hash.includes('code=');
    try {
      const authenticated = await keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        checkLoginIframe: false,
      });
      this.keycloak = keycloak;
      this.freshLogin = authenticated && backFromKeycloak;
      this.user.set(authenticated && keycloak.tokenParsed ? toUser(keycloak.tokenParsed) : null);
      this.status.set(authenticated ? 'authenticated' : 'anonymous');
    } catch (error) {
      console.error('Connexion à Keycloak impossible', error);
      this.status.set('unavailable');
    }
  }

  private async isKeycloakReachable(): Promise<boolean> {
    try {
      const response = await fetch(
        `${AUTH_CONFIG.url}/realms/${AUTH_CONFIG.realm}/.well-known/openid-configuration`,
        { signal: AbortSignal.timeout(PROBE_TIMEOUT_MS) },
      );
      return response.ok;
    } catch {
      return false;
    }
  }

  private async redirectToKeycloak(action: 'login' | 'register', returnTo: string): Promise<void> {
    this.loginError.set(null);
    await this.ready();
    if (this.status() === 'unavailable') {
      // Keycloak a pu démarrer après l'ouverture de la page
      this.startup = this.connect();
      await this.startup;
    }
    if (!this.keycloak) {
      this.loginError.set('Le service de connexion ne répond pas. Réessayez dans quelques instants.');
      return;
    }
    if (this.isAuthenticated()) return;
    await this.keycloak[action]({ redirectUri: location.origin + returnTo });
  }
}
