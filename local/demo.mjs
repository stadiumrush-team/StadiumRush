import { readFileSync } from 'node:fs';
// Prépare la démonstration : réglages Keycloak, puis des stades et des matchs créés par l'API, comme le ferait un admin.
// Peut être relancé sans risque : ce qui existe déjà est conservé.
const KC = 'http://localhost:8180', API = 'http://localhost:8080';

async function call(method, url, token, body) {
  const form = body instanceof URLSearchParams;
  const res = await fetch(url, {
    method,
    headers: {
      ...(token && { Authorization: `Bearer ${token}` }),
      ...(body && !form && { 'Content-Type': 'application/json' }),
    },
    body: body && (form ? body : JSON.stringify(body)),
  });
  const text = await res.text();
  if (!res.ok) throw new Error(`${method} ${url} : ${res.status} ${text.slice(0, 200)}`);
  try { return JSON.parse(text); } catch { return text; }
}
const login = async (realm, client_id, username, password) => (await call('POST',
  `${KC}/realms/${realm}/protocol/openid-connect/token`, null,
  new URLSearchParams({ grant_type: 'password', client_id, username, password }))).access_token;
const pause = seconds => new Promise(r => setTimeout(r, seconds * 1000));

// 1. Keycloak. Le fichier du realm n'est lu qu'à la première création : un realm plus ancien est mis à jour ici
const admin = await login('master', 'admin-cli', 'admin', 'admin');
const R = `${KC}/admin/realms/stadiumrush`;
const clientNamed = async id => (await call('GET', `${R}/clients?clientId=${id}`, admin))[0];
const management = await clientNamed('realm-management');
const managementRole = name => call('GET', `${R}/clients/${management.id}/roles/${name}`, admin);
const adminApi = (await call('GET', `${R}/client-scopes`, admin)).find(s => s.name === 'kc-admin-api');
const allowAdminApi = client => call('PUT', `${R}/clients/${client.id}/default-client-scopes/${adminApi.id}`, admin);

// Les nouveaux comptes confirment leur adresse : leurs billets y sont envoyés
await call('PUT', R, admin, {
  verifyEmail: true,
  resetPasswordAllowed: true,
  smtpServer: process.env.SMTP_USERNAME ? {
    host: 'smtp.gmail.com', port: '587', auth: 'true', starttls: 'true',
    from: process.env.SMTP_USERNAME, user: process.env.SMTP_USERNAME,
    fromDisplayName: 'StadiumRush',
    password: readFileSync('/run/secrets/smtp-password', 'utf8').trim(),
  } : { host: 'localhost', port: '1025', from: 'stadiumrush@example.invalid', fromDisplayName: 'StadiumRush' },
});
// L'administrateur gère les comptes depuis le site
await call('POST', `${R}/roles/ADMIN/composites`, admin,
  [await managementRole('view-users'), await managementRole('manage-users')]);
await allowAdminApi(await clientNamed('stadiumrush-frontend'));

// Le compte technique de notification-service
if (!await clientNamed('notification-service')) {
  await call('POST', `${R}/clients`, admin, {
    clientId: 'notification-service', secret: 'local-seulement', publicClient: false,
    serviceAccountsEnabled: true, standardFlowEnabled: false,
  });
}
const notification = await clientNamed('notification-service');
const account = await call('GET', `${R}/clients/${notification.id}/service-account-user`, admin);
await call('POST', `${R}/users/${account.id}/role-mappings/clients/${management.id}`, admin,
  [await managementRole('view-users')]);
await call('POST', `${R}/users/${account.id}/role-mappings/realm`, admin, [await call('GET', `${R}/roles/ADMIN`, admin)]);
await allowAdminApi(notification);
console.log('Keycloak prêt');

// 2. Attendre que la Gateway trouve tous les services (elle répond 503 avant)
for (const path of ['/matches', '/seats/matches/0', '/bookings/me', '/payments/me', '/tickets/me']) {
  for (let i = 0; ; i++) {
    const status = await fetch(API + path).then(res => res.status, () => 503);
    if (status < 500) break;
    if (i === 90) throw new Error(`${path} ne répond pas (${status})`);
    await pause(2);
  }
}

// 3. Stades et matchs, avec des plans réduits pour rester lisibles
const section = (code, category, rowCount, seatsPerRow) => ({ code, category, rowCount, seatsPerRow });
const STADIUMS = [
  { name: 'Stade Mohammed V', city: 'Casablanca', sections: [section('A', 'Tribune officielle', 5, 12),
    section('B', 'Tribune latérale', 6, 14), section('C', 'Virage nord', 5, 12), section('D', 'Virage sud', 5, 12)] },
  { name: 'Grand Stade de Tanger', city: 'Tanger', sections: [section('A', 'Tribune officielle', 5, 12),
    section('B', 'Tribune latérale', 6, 12), section('C', 'Virage', 6, 10)] },
  { name: 'Stade Adrar', city: 'Agadir', sections: [section('A', 'Tribune', 5, 12), section('B', 'Virage', 5, 10)] },
];
const PRICES = { 'Tribune officielle': 250, 'Tribune latérale': 150, Tribune: 150 };
const day = (n, time) => new Date(Date.now() + n * 864e5).toISOString().slice(0, 11) + time;
const MATCHES = [
  { home: 'Raja', away: 'Wydad', stadium: 0, in: 24, sales: [-1, 23] },
  { home: 'Ittihad Tanger', away: 'AS FAR', stadium: 1, in: 31, sales: [-1, 30] },
  { home: 'Wydad', away: 'RS Berkane', stadium: 0, in: 45, sales: [7, 44] },
  { home: 'Hassania Agadir', away: 'Raja', stadium: 2, in: 12, sales: [-10, 11], closed: true },
  { home: 'Ittihad Tanger', away: 'Maghreb Fès', stadium: 1, in: 60 }, // reste en brouillon
];

const token = await login('stadiumrush', 'stadiumrush-frontend', 'admin.test', 'admin123');
const known = await call('GET', `${API}/matches/admin`, token);
if (known.length < MATCHES.length) {
  const existing = await call('GET', `${API}/stadiums`, token);
  const stadiums = [];
  for (const stadium of STADIUMS) {
    stadiums.push(existing.find(s => s.name === stadium.name) ?? await call('POST', `${API}/stadiums`, token, stadium));
  }
  for (const demo of MATCHES) {
    if (known.some(m => m.match.homeTeam === demo.home && m.match.awayTeam === demo.away)) continue;
    const stadium = stadiums[demo.stadium];
    const { id } = await call('POST', `${API}/matches`, token,
      { homeTeam: demo.home, awayTeam: demo.away, kickoff: day(demo.in, '20:00:00'), stadiumId: stadium.id });
    if (!demo.sales) continue;
    await call('PUT', `${API}/matches/${id}/sales-period`, token,
      { openAt: day(demo.sales[0], '10:00:00'), closeAt: day(demo.sales[1], '20:00:00') });
    for (const s of stadium.sections) {
      await call('PUT', `${API}/matches/${id}/prices`, token,
        { sectionId: s.id, price: PRICES[s.category] ?? 80, currency: 'MAD' });
    }
    await call('POST', `${API}/matches/${id}/open-sales`, token);
    if (demo.closed) await call('POST', `${API}/matches/${id}/close-sales`, token);
  }
}

// 4. Les places sont créées par Kafka. Si seat-service n'écoutait pas encore, on les demande directement
for (const { match, sections } of await call('GET', `${API}/matches/admin`, token)) {
  const plan = `${API}/seats/matches/${match.id}`;
  for (let i = 0; !(await fetch(plan)).ok; i++) {
    if (i === 10) {
      await call('POST', `${plan}/prepare`, token,
        { sections: sections.map(({ code, rowCount, seatsPerRow }) => ({ code, rowCount, seatsPerRow })) })
        .catch(e => console.log(e.message));
    }
    if (i === 30) throw new Error(`Les places du match ${match.id} ne sont pas créées`);
    await pause(2);
  }
}
// Laisse aux services le temps de se trouver entre eux
await pause(8);
console.log('StadiumRush est prêt : http://localhost:4200');
