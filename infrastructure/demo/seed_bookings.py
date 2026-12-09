"""Replays the real booking flow through the API Gateway to load demo bookings, payments and tickets.

Runs once after `docker compose up` (service demo-seeder). Everything goes through the public API with
the Keycloak demo accounts, so Seat, Booking, Payment, Ticket and Notification Service stay consistent:
the Kafka events are the real ones. Does nothing if bookings already exist.

Standard library only: python3 seed_bookings.py also works from a terminal on the host.
"""

import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

GATEWAY = os.environ.get("GATEWAY_URL", "http://localhost:8080").rstrip("/")
KEYCLOAK = os.environ.get("KEYCLOAK_URL", "http://localhost:8180").rstrip("/")
TOKEN_URL = f"{KEYCLOAK}/realms/stadiumrush/protocol/openid-connect/token"
WAIT_SECONDS = int(os.environ.get("SEED_WAIT_SECONDS", "600"))

# (account, home team, away team, section, row, seat number). Each one is booked then paid.
PAID = [
    ("client", "Raja CA", "Wydad AC", "B", "A", 5),
    ("client", "Raja CA", "Wydad AC", "B", "A", 6),
    ("client", "AS FAR", "RS Berkane", "C", "B", 4),
    ("client2", "Raja CA", "Wydad AC", "D", "C", 7),
    ("client2", "MAS Fès", "Raja CA", "D", "A", 3),
    ("yassine", "Raja CA", "Wydad AC", "E", "A", 1),
    ("yassine", "Raja CA", "Wydad AC", "E", "A", 2),
    ("yassine", "IR Tanger", "Wydad AC", "C", "A", 6),
    ("salma", "AS FAR", "RS Berkane", "A", "A", 3),
    ("salma", "Wydad AC", "HUS Agadir", "B", "B", 8),
    ("othmane", "KAC Marrakech", "AS FAR", "B", "A", 2),
    ("othmane", "MAS Fès", "Raja CA", "C", "B", 10),
]
# Paid while the simulated bank refuses: the reservation fails and the seat is released.
REFUSED = [("mehdi", "Raja CA", "Wydad AC", "C", "A", 9)]
# Booked but never paid: the seat stays locked for 5 minutes, then the reservation expires.
UNPAID = [("imane", "Wydad AC", "HUS Agadir", "D", "A", 5)]

_tokens = {}


def log(message):
    print(f"[demo-seeder] {message}", flush=True)


def request(method, url, token=None, body=None, form=None):
    headers = {"Accept": "application/json"}
    data = None
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if body is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(body).encode()
    if form is not None:
        headers["Content-Type"] = "application/x-www-form-urlencoded"
        data = urllib.parse.urlencode(form).encode()
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=30) as response:
        raw = response.read()
        return json.loads(raw) if raw else None


def token(username):
    cached = _tokens.get(username)
    if cached and cached[1] > time.time() + 30:
        return cached[0]
    answer = request("POST", TOKEN_URL, form={
        "client_id": "stadiumrush-frontend", "grant_type": "password",
        "username": username, "password": username})
    _tokens[username] = (answer["access_token"], time.time() + answer.get("expires_in", 60))
    return answer["access_token"]


def wait_until_ready():
    """Waits for Keycloak, the Gateway and the seats of every match on sale."""
    deadline = time.time() + WAIT_SECONDS
    last_error = None
    while time.time() < deadline:
        try:
            matches = request("GET", f"{GATEWAY}/matches", token("admin"))
            on_sale = [m for m in matches if m["status"] == "SALES_OPEN"]
            if on_sale and all(m["seatsPrepared"] for m in on_sale):
                # The admin endpoints of Booking and Payment must answer too.
                request("GET", f"{GATEWAY}/bookings", token("admin"))
                request("GET", f"{GATEWAY}/payments/simulation", token("admin"))
                return matches
            last_error = "places pas encore préparées"
        except (urllib.error.URLError, ConnectionError, TimeoutError, KeyError, ValueError) as e:
            last_error = e
        time.sleep(5)
    sys.exit(f"[demo-seeder] Services indisponibles après {WAIT_SECONDS} s : {last_error}")


def call(method, url, user, body=None):
    """Retries briefly: right after startup the Gateway may not see every instance in Eureka yet."""
    for attempt in range(6):
        try:
            return request(method, url, token(user), body)
        except urllib.error.HTTPError as e:
            if e.code < 500 or attempt == 5:
                raise
        except urllib.error.URLError:
            if attempt == 5:
                raise
        time.sleep(5)


def set_scenario(scenario):
    call("PUT", f"{GATEWAY}/payments/simulation", "admin", {"scenario": scenario})


def book(entry, matches, seat_plans):
    user, home, away, section, row, number = entry
    match = next(m for m in matches if m["homeTeam"] == home and m["awayTeam"] == away)
    plan = seat_plans.get(match["id"])
    if plan is None:
        plan = seat_plans[match["id"]] = call("GET", f"{GATEWAY}/seats?matchId={match['id']}", user)
    seat = next(s for s in plan if s["sectionCode"] == section and s["rowLabel"] == row and s["number"] == number)
    reservation = call("POST", f"{GATEWAY}/bookings", user, {"matchId": match["id"], "seatId": seat["id"]})
    return reservation, f"{user} : {home} - {away}, {seat['label']}"


def pay(user, reservation):
    return call("POST", f"{GATEWAY}/bookings/{reservation['id']}/pay", user)


def main():
    log(f"Attente des services ({GATEWAY}, {KEYCLOAK})")
    matches = wait_until_ready()
    if call("GET", f"{GATEWAY}/bookings", "admin"):
        log("Des réservations existent déjà : rien à faire")
        return

    seat_plans = {}
    set_scenario("SUCCESS")
    for entry in PAID:
        reservation, label = book(entry, matches, seat_plans)
        outcome = pay(entry[0], reservation)
        log(f"Payée ({outcome['paymentStatus']}) — {label}")

    set_scenario("REFUSAL")
    try:
        for entry in REFUSED:
            reservation, label = book(entry, matches, seat_plans)
            outcome = pay(entry[0], reservation)
            log(f"Paiement refusé ({outcome['paymentStatus']}) — {label}")
    finally:
        set_scenario("SUCCESS")

    for entry in UNPAID:
        _, label = book(entry, matches, seat_plans)
        log(f"Bloquée sans paiement (expire dans 5 min) — {label}")

    log(f"Terminé : {len(PAID)} payées, {len(REFUSED)} refusée(s), {len(UNPAID)} non payée(s)")


if __name__ == "__main__":
    main()
