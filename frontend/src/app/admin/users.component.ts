import { DatePipe } from '@angular/common';
import { Component, computed, inject, resource, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { Role } from '../auth/auth.models';
import { AuthService } from '../auth/auth.service';
import { errorMessage, hasStatus } from '../shared/api-error';
import { ConfirmService } from '../shared/confirm.service';
import { fieldError, notBlank } from '../shared/form-errors';
import { StatusLabel, StatusLabelComponent } from '../shared/status-label.component';
import { ToastService } from '../shared/toast.service';
import { Account, fullName } from '../user/user.models';
import { UserService } from '../user/user.service';

const PAGE_SIZE = 20;

const required = (...validators: ValidatorFn[]) =>
  new FormControl('', { nonNullable: true, validators: [notBlank, ...validators] });
const password = () => required(Validators.minLength(8));

@Component({
  selector: 'app-users',
  imports: [DatePipe, ReactiveFormsModule, StatusLabelComponent],
  templateUrl: './users.component.html',
})
export class UsersComponent {
  private readonly users = inject(UserService);
  private readonly auth = inject(AuthService);
  private readonly confirm = inject(ConfirmService);
  private readonly toasts = inject(ToastService);
  protected readonly fieldError = fieldError;
  protected readonly fullName = fullName;

  protected readonly searchForm = new FormGroup({ text: new FormControl('', { nonNullable: true }) });
  protected readonly query = signal({ text: '', page: 0 });
  protected readonly result = resource({
    params: () => this.query(),
    loader: ({ params }) => this.users.search(params.text, params.page, PAGE_SIZE),
  });
  protected readonly pages = computed(() =>
    this.result.hasValue() ? Math.max(1, Math.ceil(this.result.value().total / PAGE_SIZE)) : 1);

  protected readonly creating = signal(false);
  protected readonly busy = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly form = new FormGroup({
    firstName: required(),
    lastName: required(),
    username: required(Validators.pattern(/^[a-z0-9._-]{3,}$/)),
    email: required(Validators.email),
    password: password(),
    role: new FormControl<Role>('CLIENT', { nonNullable: true }),
  });

  /** Compte dont on change le mot de passe. */
  protected readonly passwordFor = signal<Account | null>(null);
  protected readonly passwordForm = new FormGroup({ password: password() });

  protected status(user: Account): StatusLabel {
    if (!user.enabled) return { text: 'Bloqué', tone: 'bad' };
    return user.emailVerified ? { text: 'Actif', tone: 'ok' } : { text: 'Adresse non confirmée', tone: 'wait' };
  }

  // Un administrateur ne peut ni se bloquer ni se retirer ses droits
  protected isMe(user: Account): boolean {
    return user.id === this.auth.user()?.id;
  }

  protected find(): void {
    this.query.set({ text: this.searchForm.getRawValue().text.trim(), page: 0 });
  }

  protected goTo(page: number): void {
    this.query.update(query => ({ ...query, page }));
  }

  protected async create(): Promise<void> {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) return;
    const user = this.form.getRawValue();
    this.busy.set(true);
    this.formError.set(null);
    try {
      await this.users.create({ ...user, firstName: user.firstName.trim(), lastName: user.lastName.trim(), email: user.email.trim() });
      this.toasts.success(`Compte ${user.username} créé. Son mot de passe sera à changer à la première connexion.`);
      this.form.reset();
      this.creating.set(false);
      this.result.reload();
    } catch (error) {
      this.formError.set(hasStatus(error, 409)
        ? 'Ce nom d’utilisateur ou cette adresse e-mail est déjà utilisé.'
        : errorMessage(error, 'Le compte n’a pas été créé. Réessayez dans un instant.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async changeRole(user: Account): Promise<void> {
    const role: Role = user.role === 'ADMIN' ? 'CLIENT' : 'ADMIN';
    const confirmed = await this.confirm.ask(role === 'ADMIN'
      ? {
          title: `Donner les droits d’administrateur à ${fullName(user)} ?`,
          text: 'Cette personne pourra gérer les matchs, les ventes et tous les comptes. Elle ne pourra plus réserver de place.',
          action: 'Donner les droits',
        }
      : {
          title: `Retirer les droits d’administrateur à ${fullName(user)} ?`,
          text: 'Cette personne redeviendra un client.',
          action: 'Retirer les droits',
          danger: true,
        });
    if (confirmed) {
      await this.apply(() => this.users.setRole(user.id, role), 'Rôle modifié. Il s’applique à la prochaine connexion, ou dans les 5 minutes.');
    }
  }

  protected async toggleEnabled(user: Account): Promise<void> {
    if (user.enabled) {
      const confirmed = await this.confirm.ask({
        title: `Bloquer le compte de ${fullName(user)} ?`,
        text: 'Cette personne ne pourra plus se connecter. Ses réservations et ses billets sont conservés.',
        action: 'Bloquer le compte',
        danger: true,
      });
      if (!confirmed) return;
    }
    await this.apply(() => this.users.setEnabled(user, !user.enabled), user.enabled ? 'Compte bloqué.' : 'Compte débloqué.');
  }

  protected confirmEmail(user: Account): Promise<void> {
    return this.apply(() => this.users.confirmEmail(user), 'Adresse confirmée. Les e-mails en attente vont partir.');
  }

  protected askPassword(user: Account): void {
    this.passwordForm.reset();
    this.passwordFor.set(user);
  }

  protected async savePassword(user: Account): Promise<void> {
    this.passwordForm.markAllAsTouched();
    if (this.passwordForm.invalid) return;
    await this.apply(() => this.users.setTemporaryPassword(user, this.passwordForm.getRawValue().password),
      `Mot de passe provisoire enregistré pour ${user.username}.`);
    this.passwordFor.set(null);
  }

  private async apply(action: () => Promise<unknown>, done: string): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    try {
      await action();
      this.toasts.success(done);
    } catch (error) {
      this.toasts.error(errorMessage(error, 'La modification n’a pas abouti. Réessayez dans un instant.'));
    } finally {
      this.busy.set(false);
      this.result.reload();
    }
  }
}
