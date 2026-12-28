-- Deux matchs de démonstration, ajoutés seulement si la base est vide.
WITH s AS (
    INSERT INTO stadium (name, city, capacity)
    SELECT * FROM (VALUES ('Stade Mohammed V', 'Casablanca', 45000),
                          ('Grand Stade de Tanger', 'Tanger', 68000)) v
    WHERE NOT EXISTS (SELECT 1 FROM matches)
    RETURNING id, city
)
INSERT INTO matches (home_team, away_team, kickoff, sales_open_at, sales_close_at, status, seats_prepared, stadium_id)
SELECT m.home, m.away, m.kickoff::timestamp, '2026-12-01', m.kickoff::timestamp, 'SALES_OPEN', false, s.id
FROM (VALUES ('Raja Casablanca', 'Wydad Casablanca', '2027-02-14 20:00', 'Casablanca'),
             ('IR Tanger', 'AS FAR', '2027-02-21 18:00', 'Tanger')) m(home, away, kickoff, city)
JOIN s ON s.city = m.city;
