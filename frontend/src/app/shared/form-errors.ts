import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Message d'un champ invalide, affiché seulement une fois le champ quitté ou le formulaire envoyé. */
export function fieldError(control: AbstractControl): string | null {
  if (control.valid || control.disabled || !control.touched) return null;
  const errors = control.errors ?? {};
  if (errors['required'] || errors['blank']) return 'Ce champ est obligatoire.';
  if (errors['email']) return 'Cette adresse e-mail n’est pas valide.';
  if (errors['min']) return `La valeur minimale est ${errors['min'].min}.`;
  if (errors['max']) return `La valeur maximale est ${errors['max'].max}.`;
  if (errors['minlength']) return `Il faut au moins ${errors['minlength'].requiredLength} caractères.`;
  if (errors['maxlength']) return `Il faut au plus ${errors['maxlength'].requiredLength} caractères.`;
  if (errors['pattern']) return 'Ce format n’est pas accepté.';
  if (errors['past']) return 'Choisissez une date dans le futur.';
  return errors['message'] ?? 'Cette valeur n’est pas valide.';
}

/** Refuse un texte vide ou fait d'espaces. */
export const notBlank: ValidatorFn = ({ value }): ValidationErrors | null =>
  typeof value === 'string' && value.trim() ? null : { blank: true };

export const inFuture: ValidatorFn = ({ value }): ValidationErrors | null =>
  !value || new Date(value) > new Date() ? null : { past: true };

/** « 2027-01-22T20:00:00 » vers la valeur d'un champ date et heure. */
export function toDateTimeInput(value: string | null): string {
  return value ? value.slice(0, 16) : '';
}
