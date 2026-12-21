#!/usr/bin/env python3
"""Writes random TRFREQ records (legacy/copybooks/TRFREQ.cpy) to stdout, to compare
the transfer-check service with legacy TRFCHK on far more cases than the golden master.

Weighted towards the edges the check cares about: zero amounts and rates, unknown
channels, balances and daily limits exactly at the debit, payees around 24 hours old
and with no earlier transfers, amounts around SGD 2,000, and values too large for the
legacy work fields.
  gen_trfreq.py [count] [seed]
"""
import random
import sys

CHANNELS = ["MOB", "IBK", "WAL"]
ODD_CHANNELS = ["ATM", "mob", "   ", "BRN"]
CCY_RATES = {"SGD": (1000000, 1000000), "USD": (1300000, 1400000), "EUR": (1400000, 1500000),
             "GBP": (1650000, 1750000), "AUD": (850000, 900000), "MYR": (290000, 310000),
             "JPY": (8500, 9000)}


def pick_amount(r):
    roll = r.random()
    if roll < 0.03:
        return 0
    if roll < 0.25:
        return r.randint(190000, 210000)               # around SGD 2,000
    if roll < 0.28:
        return r.randint(10**10, 10**11 - 1)            # very large
    return int(10 ** r.uniform(0, 9))


def pick_rate(r, ccy):
    roll = r.random()
    if roll < 0.02:
        return 0
    if roll < 0.04:
        return r.randint(1, 999999999)                  # anything the field holds
    lo, hi = CCY_RATES[ccy]
    return r.randint(lo, hi)


def record(r, n):
    channel = r.choice(ODD_CHANNELS) if r.random() < 0.03 else r.choice(CHANNELS)
    ccy = "SGD" if r.random() < 0.5 else r.choice(list(CCY_RATES))
    amount = pick_amount(r)
    rate = pick_rate(r, ccy)
    debit = amount * rate // 10**6
    near = lambda: min(10**13 - 1, max(0, debit + r.choice([-2, -1, 0, 0, 1, 2])))
    balance = near() if r.random() < 0.2 else r.randint(0, 10**r.randint(1, 13) - 1)
    used = r.randint(0, 10**r.randint(1, 13) - 1) if r.random() < 0.9 else 0
    limit = used + near() if r.random() < 0.2 else r.randint(0, 10**r.randint(1, 13) - 1)
    limit = min(limit, 10**13 - 1)
    age = r.choice([0, 1, 23, 24, 25]) if r.random() < 0.3 else r.randint(0, 99999)
    count = 0 if r.random() < 0.4 else r.choice([1, r.randint(1, 99999)])
    return (f"R{n:011d}C{r.randint(0, 10**9 - 1):09d}{channel}P{r.randint(0, 10**9 - 1):09d}"
            f"{age:05d}{count:05d}{ccy}{amount:011d}{rate:09d}{balance:013d}{used:013d}{limit:013d}")


def main():
    count = int(sys.argv[1]) if len(sys.argv) > 1 else 10000
    r = random.Random(int(sys.argv[2]) if len(sys.argv) > 2 else 4)
    out = sys.stdout
    for n in range(1, count + 1):
        line = record(r, n)
        assert len(line) == 107, line
        out.write(line + "\n")


if __name__ == "__main__":
    main()
