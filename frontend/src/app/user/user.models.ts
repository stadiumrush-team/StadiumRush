import { Role } from '../auth/auth.models';

/** Un compte tel que Keycloak le renvoie. */
export interface KeycloakUser {
  id: string;
  username: string;
  firstName?: string;
  lastName?: string;
  email?: string;
  emailVerified: boolean;
  enabled: boolean;
  createdTimestamp?: number;
}

export interface KeycloakRole {
  id: string;
  name: string;
}

export interface Account extends KeycloakUser {
  role: Role;
}

export interface NewUser {
  username: string;
  email: string;
  firstName: string;
  lastName: string;
  password: string;
  role: Role;
}

export function fullName(user: KeycloakUser): string {
  return [user.firstName, user.lastName].filter(Boolean).join(' ') || user.username;
}
