"""Read-only proof: does NationalIdGuard's AADHAAR rule (IN/pack.json:258) match plain random UUIDs?

Same regex and Verhoeff tables as the Java guard at main-all a443429a. Seeded, so the result is repeatable.
"""
import random
import re
import uuid

RX = re.compile(r"(?<![0-9])[2-9][0-9]{3}[ -]?[0-9]{4}[ -]?[0-9]{4}(?![0-9])")
D = ["0123456789", "1234067895", "2340178956", "3401289567", "4012395678",
     "5987604321", "6598710432", "7659821043", "8765932104", "9876543210"]
P = ["0123456789", "1576283094", "5803796142", "8916043527",
     "9453126870", "4286573901", "2793806415", "7046913258"]


def verhoeff(digits):
    c = 0
    for i, ch in enumerate(reversed(digits)):
        c = int(D[c][int(P[i % 8][int(ch)])])
    return c == 0


rng = random.Random(20261122)
n = 1_000_000
hits = 0
sample = None
for _ in range(n):
    u = str(uuid.UUID(int=rng.getrandbits(128), version=4))
    if any(verhoeff(re.sub(r"[^0-9]", "", m.group())) for m in RX.finditer(u)):
        hits += 1
        sample = sample or u
print(f"random v4 UUIDs={n} flagged={hits} rate=1 in {n / hits if hits else float('inf'):.0f} first={sample}")
