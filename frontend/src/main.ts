import { Component, signal } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';

@Component({
  selector: 'app-root',
  templateUrl: './matches.html',
})
class MatchList {
  readonly matches = [
    { id: 1, teams: 'Paris SG – Marseille', date: 'Samedi 16 janvier · 20 h 45', stadium: 'Parc des Princes', price: '35 €' },
    { id: 2, teams: 'Lyon – Lille', date: 'Dimanche 17 janvier · 18 h', stadium: 'Groupama Stadium', price: '25 €' },
  ];

  readonly selectedMatch = signal<number | null>(null);
}

bootstrapApplication(MatchList).catch(console.error);
