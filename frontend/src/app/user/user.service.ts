import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Role } from '../auth/auth.models';
import { hasStatus } from '../shared/api-error';
import { Account, KeycloakRole, KeycloakUser, NewUser, fullName } from './user.models';

/**
 * Gestion des comptes par l'administrateur. La Gateway transmet /users à l'API d'administration de Keycloak,
 * qui vérifie elle-même les droits : les comptes ne sont copiés dans aucun autre service.
 */
@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly http = inject(HttpClient);
  private readonly names = new Map<string, Promise<string>>();

  async search(text: string, page: number, size: number): Promise<{ accounts: Account[]; total: number }> {
    const filter: Record<string, string> = text ? { search: text } : {};
    const [users, total] = await Promise.all([
      firstValueFrom(this.http.get<KeycloakUser[]>('/users', { params: { ...filter, first: page * size, max: size } })),
      firstValueFrom(this.http.get<number>('/users/count', { params: filter })),
    ]);
    const accounts = await Promise.all(users.map(async user => ({ ...user, role: await this.roleOf(user.id) })));
    return { accounts, total };
  }

  async create(user: NewUser): Promise<void> {
    await firstValueFrom(this.http.post('/users', {
      username: user.username,
      email: user.email,
      firstName: user.firstName,
      lastName: user.lastName,
      enabled: true,
      emailVerified: true,
      // Provisoire : la personne choisit le sien à sa première connexion
      credentials: [{ type: 'password', value: user.password, temporary: true }],
    }));
    if (user.role !== 'ADMIN') return;
    const [created] = await firstValueFrom(this.http.get<KeycloakUser[]>('/users', {
      params: { username: user.username, exact: true },
    }));
    await this.setRole(created.id, 'ADMIN');
  }

  setEnabled(user: KeycloakUser, enabled: boolean): Promise<unknown> {
    return this.change(user.id, { enabled });
  }

  confirmEmail(user: KeycloakUser): Promise<unknown> {
    return this.change(user.id, { emailVerified: true });
  }

  setTemporaryPassword(user: KeycloakUser, password: string): Promise<unknown> {
    return firstValueFrom(this.http.put(`/users/${user.id}/reset-password`, {
      type: 'password', value: password, temporary: true,
    }));
  }

  async setRole(userId: string, role: Role): Promise<void> {
    const url = `/users/${userId}/role-mappings/realm`;
    const [current, available] = await Promise.all([
      firstValueFrom(this.http.get<KeycloakRole[]>(url)),
      firstValueFrom(this.http.get<KeycloakRole[]>(`${url}/available`)),
    ]);
    const wanted = available.filter(item => item.name === role);
    if (wanted.length) await firstValueFrom(this.http.post(url, wanted));
    const admin = current.filter(item => item.name === 'ADMIN');
    if (role === 'CLIENT' && admin.length) await firstValueFrom(this.http.delete(url, { body: admin }));
  }

  /** Nom d'un client à partir de l'identifiant enregistré dans les réservations. Gardé en mémoire. */
  nameOf(userId: string): Promise<string> {
    let name = this.names.get(userId);
    if (!name) {
      name = firstValueFrom(this.http.get<KeycloakUser>(`/users/${encodeURIComponent(userId)}`))
        .then(fullName)
        .catch(error => {
          if (hasStatus(error, 404)) return 'Compte supprimé';
          this.names.delete(userId);
          return 'Nom indisponible';
        });
      this.names.set(userId, name);
    }
    return name;
  }

  // Keycloak remplace tout le compte : on repart de sa version actuelle pour ne rien effacer
  private async change(userId: string, changes: Partial<KeycloakUser>): Promise<unknown> {
    const current = await firstValueFrom(this.http.get<KeycloakUser>(`/users/${userId}`));
    return firstValueFrom(this.http.put(`/users/${userId}`, { ...current, ...changes }));
  }

  private async roleOf(userId: string): Promise<Role> {
    const roles = await firstValueFrom(this.http.get<KeycloakRole[]>(`/users/${userId}/role-mappings/realm`));
    return roles.some(role => role.name === 'ADMIN') ? 'ADMIN' : 'CLIENT';
  }
}
