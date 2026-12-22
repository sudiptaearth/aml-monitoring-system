#!/usr/bin/env python3
"""
FD-AML synthetic transaction generator (case study §17, §22: synthetic data only).

Signs in as a demo user that may ingest (default: admin), then posts transaction events to
POST /api/v1/transactions/events through the API gateway, each with an Idempotency-Key.

Everything is deterministic for a given --seed and --anchor: event ids, amounts and times are the same on every
run, so running the command a second time is a replay. A replay should report "replayed" for every event and
create nothing new, which is the Phase 2 exit check ("replaying the same event file creates no duplicates").

Planted patterns (for the Phase 3 monitoring rules, §6):
  UNUSUAL_AMOUNT       one transfer far above the customer's usual amount
  STRUCTURING          repeated cash deposits just under 50,000 within two days
  RAPID_MOVEMENT       a large incoming credit moved out again within an hour
  ACTIVITY_DEVIATION   a quiet customer with a sudden burst of payments in the last week

A small share of events is deliberately invalid so you can see quarantine (HTTP 400, ingestion_errors).

Standard library only, Python 3.9+. Run from the repository root:
  python3 tools/demo-data/generate_transactions.py
  python3 tools/demo-data/generate_transactions.py --transactions 50000 --workers 16
"""
import argparse
import http.client
import json
import random
import sys
import threading
import time
import urllib.error
import urllib.request
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from decimal import ROUND_HALF_UP, Decimal

TYPES_BY_DIRECTION = {
    "OUTGOING": ["TRANSFER", "PAYMENT", "CARD_PAYMENT", "CASH_WITHDRAWAL", "WIRE"],
    "INCOMING": ["TRANSFER", "CASH_DEPOSIT", "WIRE"],
}
CHANNEL_BY_TYPE = {
    "TRANSFER": ["ONLINE", "MOBILE", "BRANCH"],
    "PAYMENT": ["ONLINE", "MOBILE"],
    "CARD_PAYMENT": ["POS", "ONLINE"],
    "CASH_WITHDRAWAL": ["ATM", "BRANCH"],
    "CASH_DEPOSIT": ["BRANCH", "ATM"],
    "WIRE": ["BRANCH", "ONLINE"],
}
CURRENCIES = ["INR"] * 85 + ["USD"] * 7 + ["EUR"] * 4 + ["AED"] * 4


def money(value):
    return Decimal(value).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


def iso(dt):
    return dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def build_events(args):
    """Returns (events, planted) where each event is a dict in the §6 sample shape."""
    rnd = random.Random(args.seed)
    anchor = datetime.fromisoformat(args.anchor.replace("Z", "+00:00"))
    start = anchor - timedelta(days=args.days)
    customers = [f"CUS-{10001 + i}" for i in range(args.customers)]
    # Typical amount per customer: a few hundred to a few hundred thousand INR.
    typical = {c: money(10 ** rnd.uniform(2.5, 5.3)) for c in customers}
    events = []
    planted = {}

    def add(customer, when, amount, direction, ttype=None, channel=None, currency=None):
        ttype = ttype or rnd.choice(TYPES_BY_DIRECTION[direction])
        events.append({
            "customerId": customer,
            "transactionTimestamp": iso(when),
            "amount": money(amount),
            "currency": currency or rnd.choice(CURRENCIES),
            "transactionType": ttype,
            "channel": channel or rnd.choice(CHANNEL_BY_TYPE[ttype]),
            "direction": direction,
        })

    def random_time(lo=start, hi=anchor):
        return lo + timedelta(seconds=rnd.randint(0, int((hi - lo).total_seconds())))

    # Pick the customers who carry each planted pattern (disjoint sets).
    pool = customers[:]
    rnd.shuffle(pool)
    n = max(1, args.customers // 100)
    planted["UNUSUAL_AMOUNT"], pool = pool[:n], pool[n:]
    planted["STRUCTURING"], pool = pool[:n], pool[n:]
    planted["RAPID_MOVEMENT"], pool = pool[:n], pool[n:]
    planted["ACTIVITY_DEVIATION"], pool = pool[:n], pool[n:]
    quiet = set(planted["ACTIVITY_DEVIATION"])

    for c in planted["UNUSUAL_AMOUNT"]:
        add(c, random_time(anchor - timedelta(days=10)), typical[c] * rnd.randint(40, 80), "OUTGOING",
            "WIRE", "ONLINE", "INR")
    for c in planted["STRUCTURING"]:
        base = random_time(start, anchor - timedelta(days=3))
        for _ in range(rnd.randint(6, 9)):
            add(c, base + timedelta(minutes=rnd.randint(0, 48 * 60)), rnd.randint(45000, 49900), "INCOMING",
                "CASH_DEPOSIT", "BRANCH", "INR")
    for c in planted["RAPID_MOVEMENT"]:
        when = random_time(start, anchor - timedelta(days=1))
        amount = money(rnd.randint(800000, 2500000))
        add(c, when, amount, "INCOMING", "WIRE", "ONLINE", "INR")
        add(c, when + timedelta(minutes=rnd.randint(10, 55)), amount * Decimal("0.96"), "OUTGOING", "WIRE",
            "ONLINE", "INR")
    for c in planted["ACTIVITY_DEVIATION"]:
        add(c, random_time(start, anchor - timedelta(days=60)), typical[c], "OUTGOING")
        for _ in range(rnd.randint(12, 18)):
            add(c, random_time(anchor - timedelta(days=7)), typical[c] * Decimal(f"{rnd.uniform(2, 6):.4f}"), "OUTGOING",
                "PAYMENT", "MOBILE", "INR")

    # Ordinary background activity fills up to the requested total.
    active = [c for c in customers if c not in quiet]
    while len(events) < args.transactions:
        c = rnd.choice(active)
        direction = "OUTGOING" if rnd.random() < 0.6 else "INCOMING"
        add(c, random_time(), typical[c] * Decimal(f"{rnd.uniform(0.2, 1.8):.4f}"), direction)

    # Stable order by time, then ids derived from position.
    events.sort(key=lambda e: (e["transactionTimestamp"], e["customerId"]))
    for i, e in enumerate(events, start=1):
        e["eventId"] = f"demo-{args.seed}-{i:06d}"
        e["transactionId"] = f"TXN-{args.seed}{i:06d}"

    # Deliberately broken copies of a few events, with ids of their own (they are quarantined, not stored).
    bad_count = int(len(events) * args.invalid_rate)
    for j in range(bad_count):
        e = dict(events[rnd.randrange(len(events))])
        e["eventId"] = f"demo-{args.seed}-bad-{j + 1:04d}"
        e["transactionId"] = f"TXN-{args.seed}BAD{j + 1:04d}"
        kind = j % 4
        if kind == 0:
            e["currency"] = "INX"
        elif kind == 1:
            e["amount"] = money(-abs(e["amount"]))
        elif kind == 2:
            e["transactionTimestamp"] = e["transactionTimestamp"].rstrip("Z")
        else:
            e["direction"] = "SIDEWAYS"
        events.append(e)
    return events, planted


STARTUP_WAIT_SECONDS = 300
RETRY_SECONDS = 5


class Client:
    def __init__(self, base_url, username, password, timeout):
        self.base = base_url.rstrip("/")
        self.username = username
        self.password = password
        self.timeout = timeout
        self.token = None
        self.lock = threading.RLock()  # signing in again happens under it, and may have to wait
        self.said_waiting = False

    def _request(self, method, path, body=None, headers=None):
        """
        Sends a request, and tries again while the stack is starting: until then nothing answers, answers are too slow,
        or the gateway says 503. Sending an event twice is safe, because its Idempotency-Key stays the same.
        """
        deadline = time.monotonic() + STARTUP_WAIT_SECONDS
        while True:
            try:
                status, answer = self._send(method, path, body, headers)
                if status not in (502, 503, 504):
                    return status, answer
                problem = f"HTTP {status}"
            except (OSError, http.client.HTTPException) as err:
                problem = str(getattr(err, "reason", None) or err) or type(err).__name__
            if time.monotonic() >= deadline:
                raise SystemExit(f"\nNo answer from {self.base} after {STARTUP_WAIT_SECONDS // 60} minutes ({problem}).\n"
                                 "Check the system with ./run.sh status (or run-local status, without Docker). When all "
                                 "services are healthy, run this again: "
                                 "events that were already stored are not added twice.")
            self._say_waiting(problem)
            time.sleep(RETRY_SECONDS)

    def _say_waiting(self, problem):
        with self.lock:
            if not self.said_waiting:
                print(f"The services are not ready yet ({problem}). Waiting up to {STARTUP_WAIT_SECONDS // 60} minutes...",
                      flush=True)
                self.said_waiting = True

    def _send(self, method, path, body, headers):
        data = None if body is None else json.dumps(body, default=float).encode()
        req = urllib.request.Request(self.base + path, data=data, method=method)
        req.add_header("Content-Type", "application/json")
        for k, v in (headers or {}).items():
            req.add_header(k, v)
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                return resp.status, resp.read()
        except urllib.error.HTTPError as err:
            return err.code, err.read()

    def login(self):
        status, body = self._request("POST", "/api/v1/auth/login",
                                     {"username": self.username, "password": self.password})
        if status != 200:
            raise SystemExit(f"Sign-in as '{self.username}' failed with HTTP {status}: {body[:200]!r}")
        self.token = json.loads(body)["accessToken"]

    def post_event(self, event):
        for attempt in range(2):
            token = self.token
            status, body = self._request("POST", "/api/v1/transactions/events", event, {
                "Authorization": f"Bearer {token}",
                "Idempotency-Key": event["eventId"],
                "X-Correlation-Id": f"demo-gen-{event['eventId']}",
            })
            if status == 401 and attempt == 0:
                with self.lock:  # access tokens last 15 minutes; sign in again once
                    if self.token == token:
                        self.login()
                continue
            return status, body
        return status, body


def classify(status, body):
    if status == 201:
        return "created"
    if status == 200:
        return "replayed"
    if status == 400:
        return "quarantined"
    if status == 409:
        try:
            code = json.loads(body).get("code")
        except ValueError:
            code = None
        return "duplicate" if code == "DUPLICATE_EVENT" else "conflict"
    return f"http_{status}"


def send_transfer(args):
    """One transfer dated now, to try a rule: the demo events are all older than a rule change made today."""
    number = int(time.time())
    client = Client(args.base_url, args.username, args.password, args.timeout)
    client.token = args.token
    if not client.token:
        client.login()
    status, body = client.post_event({
        "eventId": f"try-{number}", "transactionId": f"TXN-TRY-{number}", "customerId": "CUS-TRY-1",
        "transactionTimestamp": iso(datetime.now(timezone.utc)), "amount": money(args.transfer), "currency": "INR",
        "transactionType": "WIRE", "channel": "ONLINE", "direction": "OUTGOING"})
    print(f"{classify(status, body)}: TXN-TRY-{number}, {money(args.transfer):,} INR for CUS-TRY-1 (HTTP {status})")
    return 0 if status == 201 else 1


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--base-url", default="http://localhost:8080", help="API gateway (default %(default)s)")
    p.add_argument("--username", default="admin", help="demo user allowed to ingest (default %(default)s)")
    p.add_argument("--password", default="Demo@2026!")
    p.add_argument("--token", help="use this bearer token instead of signing in (for calling the service directly)")
    p.add_argument("--customers", type=int, default=500)
    p.add_argument("--transactions", type=int, default=5000, help="valid events to send (plan target: 50000)")
    p.add_argument("--days", type=int, default=90, help="history length before --anchor")
    p.add_argument("--anchor", default="2026-12-20T00:00:00Z",
                   help="latest event time; keep it fixed so reruns are exact replays (default %(default)s)")
    p.add_argument("--seed", type=int, default=42)
    p.add_argument("--invalid-rate", type=float, default=0.01, help="share of extra invalid events")
    p.add_argument("--workers", type=int, default=8)
    p.add_argument("--timeout", type=float, default=15)
    p.add_argument("--transfer", type=Decimal, metavar="AMOUNT",
                   help="send one outgoing INR transfer of this amount, dated now, for CUS-TRY-1, and nothing else")
    p.add_argument("--dry-run", action="store_true", help="print a sample and the planted customers, send nothing")
    args = p.parse_args()
    if args.transfer is not None:
        return send_transfer(args)

    events, planted = build_events(args)
    print(f"Prepared {len(events)} events for {args.customers} customers "
          f"(seed {args.seed}, {args.days} days up to {args.anchor}).")
    for name, cs in planted.items():
        print(f"  planted {name:<19} {', '.join(cs)}")
    if args.dry_run:
        print(json.dumps(events[0], default=float, indent=2))
        return 0

    client = Client(args.base_url, args.username, args.password, args.timeout)
    if args.token:
        client.token = args.token
    else:
        client.login()
    counts = Counter()
    samples = {}
    started = time.monotonic()
    done = 0
    with ThreadPoolExecutor(max_workers=args.workers) as pool:
        for status, body in pool.map(client.post_event, events):
            kind = classify(status, body)
            counts[kind] += 1
            samples.setdefault(kind, body[:300].decode(errors="replace"))
            done += 1
            if done % 500 == 0 or done == len(events):
                rate = done / max(time.monotonic() - started, 0.001)
                print(f"  {done}/{len(events)} sent ({rate:.0f}/s)", flush=True)

    print("\nResult:")
    for kind in ("created", "replayed", "quarantined", "duplicate", "conflict"):
        print(f"  {kind:<12} {counts.pop(kind, 0)}")
    for kind, n in counts.items():
        print(f"  {kind:<12} {n}   e.g. {samples[kind]}")
    if "quarantined" in samples:
        print(f"\nExample quarantine response: {samples['quarantined']}")
    return 0 if not counts else 1


if __name__ == "__main__":
    sys.exit(main())
