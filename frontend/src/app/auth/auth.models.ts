export type Role = 'CLIENT' | 'ADMIN';

// unavailable : Keycloak ne répond pas. Les matchs restent consultables, sans compte.
export type AuthStatus = 'loading' | 'anonymous' | 'authenticated' | 'unavailable';

export interface AuthUser {
  id: string;
  username: string;
  displayName: string;
  email: string | null;
  initials: string;
  roles: string[];
}
