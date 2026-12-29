import { Component, computed, inject, resource, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl, FormArray, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatchService } from '../match/match.service';
import { StadiumMapComponent } from '../seat/stadium-map.component';
import { errorMessage } from '../shared/api-error';
import { fieldError, notBlank } from '../shared/form-errors';
import { ToastService } from '../shared/toast.service';

const MAX_SECTIONS = 26;

const text = (value = '', max = 100) =>
  new FormControl(value, { nonNullable: true, validators: [notBlank, Validators.maxLength(max)] });
const count = (value: number) => new FormControl<number | null>(value, [
  Validators.required, Validators.min(1), Validators.max(50), Validators.pattern(/^\d+$/),
]);
const newSection = (code: string, category = 'Tribune') => new FormGroup({
  code: text(code, 5), category: text(category, 50), rowCount: count(5), seatsPerRow: count(12),
});

function uniqueCodes(control: AbstractControl): ValidationErrors | null {
  const codes = (control.value as { code: string }[]).map(section => section.code.trim().toUpperCase()).filter(Boolean);
  return new Set(codes).size === codes.length ? null : { message: 'Deux sections ne peuvent pas porter le même code.' };
}

@Component({
  selector: 'app-stadiums',
  imports: [ReactiveFormsModule, StadiumMapComponent],
  templateUrl: './stadiums.component.html',
})
export class StadiumsComponent {
  private readonly matches = inject(MatchService);
  private readonly toasts = inject(ToastService);
  protected readonly fieldError = fieldError;
  protected readonly maxSections = MAX_SECTIONS;

  protected readonly stadiums = resource({ loader: () => this.matches.stadiums() });
  protected readonly creating = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly sections = new FormArray([newSection('A'), newSection('B', 'Virage')], uniqueCodes);
  protected readonly form = new FormGroup({ name: text(), city: text(), sections: this.sections });

  private readonly draft = toSignal(this.sections.valueChanges, { initialValue: this.sections.value });
  /** Aperçu du stade pendant la saisie. */
  protected readonly preview = computed(() => this.draft().map(section => {
    const total = Math.max(0, (section.rowCount ?? 0) * (section.seatsPerRow ?? 0));
    return { code: section.code ?? '', category: section.category ?? '', total: total || 1, free: total || 1 };
  }));
  protected readonly capacity = computed(() =>
    this.draft().reduce((sum, section) => sum + (section.rowCount ?? 0) * (section.seatsPerRow ?? 0), 0));

  protected addSection(): void {
    const used = this.sections.getRawValue().map(section => section.code.trim().toUpperCase());
    const free = [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'].find(letter => !used.includes(letter)) ?? '';
    this.sections.push(newSection(free));
  }

  protected async save(): Promise<void> {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) return;
    const { name, city, sections } = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    try {
      await this.matches.createStadium({
        name: name.trim(),
        city: city.trim(),
        sections: sections.map(section => ({
          code: section.code.trim(), category: section.category.trim(),
          rowCount: section.rowCount!, seatsPerRow: section.seatsPerRow!,
        })),
      });
      this.toasts.success(`${name.trim()} est ajouté. Vous pouvez y programmer un match.`);
      this.creating.set(false);
      this.sections.clear();
      this.sections.push(newSection('A'));
      this.sections.push(newSection('B', 'Virage'));
      this.form.controls.name.reset();
      this.form.controls.city.reset();
      this.form.markAsUntouched();
      this.stadiums.reload();
    } catch (error) {
      this.error.set(errorMessage(error, 'Le stade n’a pas été enregistré. Réessayez dans un instant.'));
    } finally {
      this.saving.set(false);
    }
  }
}
