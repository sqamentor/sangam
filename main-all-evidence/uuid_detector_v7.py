import runpy,re,random,uuid,calendar
m=runpy.run_path(r"C:\Users\LOKEND~2\AppData\Local\Temp\claude\a585b50a8cc60b1f\a6ce8b46-6541-432f-8307-53149f17c5d8\scratchpad\uuid_detector.py",run_name="x")
RX,v=m["RX"],m["verhoeff"]
t=calendar.timegm((2026,11,22,0,0,0))*1000; r=random.Random(20261122); n=1000000; h=c=0; first=None
for _ in range(n):
    ms=t+r.randrange(86400000)
    x=(ms<<80)|(7<<76)|(r.getrandbits(12)<<64)|(2<<62)|r.getrandbits(62)
    u=str(uuid.UUID(int=x)); g=[a.group() for a in RX.finditer(u) if v(re.sub(r"\D","",a.group()))]
    if g:
        h+=1; first=first or u; c+=any("-" not in a for a in g)
print(f"UUIDv7 of 2026-11-22: n={n} flagged={h} rate=1 in {n/h if h else 0:.0f} with_12_contiguous_digits={c} first={first}")
