import { Component, inject, input, resource } from '@angular/core';
import { UserService } from './user.service';

/** Affiche le nom d'un client à partir de son identifiant. */
@Component({
  selector: 'app-customer-name',
  template: `{{ name.value() ?? '…' }}`,
})
export class CustomerNameComponent {
  private readonly users = inject(UserService);
  readonly userId = input.required<string>();
  protected readonly name = resource({
    params: () => this.userId(),
    loader: ({ params }) => this.users.nameOf(params),
  });
}
