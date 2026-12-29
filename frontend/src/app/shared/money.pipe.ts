import { Pipe, PipeTransform } from '@angular/core';

const amounts = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 });

/** 150 et MAD donnent « 150 MAD ». Les centimes n'apparaissent que s'il y en a. */
@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(amount: number | null | undefined, currency?: string | null): string {
    return amount === null || amount === undefined ? '' : `${amounts.format(amount)}\u00a0${currency || 'MAD'}`;
  }
}
