// Prépare la configuration Angular du lancement local.
// Les polices Google restent chargées par le navigateur : le site démarre donc même si la connexion coupe.
import { readFileSync, writeFileSync } from 'node:fs';

const config = JSON.parse(readFileSync('/src/angular.json', 'utf8'));
config.projects.stadiumrush.architect.build.options.optimization = { scripts: true, styles: true, fonts: false };
writeFileSync('/app/angular.json', JSON.stringify(config, null, 2));
