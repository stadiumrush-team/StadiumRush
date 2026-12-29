import { Component, inject, resource, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatchService } from '../match/match.service';
import { errorMessage } from '../shared/api-error';
import { fieldError, inFuture, notBlank } from '../shared/form-errors';
import { ToastService } from '../shared/toast.service';

@Component({
  selector: 'app-match-create',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './match-create.component.html',
})
export class MatchCreateComponent {
  private readonly matches = inject(MatchService);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  protected readonly fieldError = fieldError;

  protected readonly stadiums = resource({ loader: () => this.matches.stadiums() });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = new FormGroup({
    homeTeam: new FormControl('', { nonNullable: true, validators: [notBlank, Validators.maxLength(100)] }),
    awayTeam: new FormControl('', { nonNullable: true, validators: [notBlank, Validators.maxLength(100)] }),
    kickoff: new FormControl('', { nonNullable: true, validators: [Validators.required, inFuture] }),
    stadiumId: new FormControl<number | null>(null, Validators.required),
  });

  protected async save(): Promise<void> {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) return;
    const { homeTeam, awayTeam, kickoff, stadiumId } = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    try {
      const match = await this.matches.create(
        { homeTeam: homeTeam.trim(), awayTeam: awayTeam.trim(), kickoff }, stadiumId!);
      this.toasts.success('Match créé en brouillon. Fixez maintenant les tarifs et la période de vente.');
      await this.router.navigate(['/admin/matchs', match.id]);
    } catch (error) {
      this.error.set(errorMessage(error, 'Le match n’a pas été créé. Réessayez dans un instant.'));
    } finally {
      this.saving.set(false);
    }
  }
}
