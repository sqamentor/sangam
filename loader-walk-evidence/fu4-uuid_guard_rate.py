import re, random, subprocess, json
files = subprocess.run(['git','grep','-l','"nationalIdentifiers"','a443429ad','--','*src/main/resources/*'],capture_output=True,text=True).stdout.split()
def find(o):
    if isinstance(o, dict):
        for k,v in o.items():
            if k=='nationalIdentifiers':
                yield from v
            else:
                yield from find(v)
    elif isinstance(o, list):
        for v in o: yield from find(v)
ids=[]
for f in files:
    for i in find(json.loads(subprocess.run(['git','show',f],capture_output=True).stdout.decode('utf-8'))):
        if i.get('code')=='AADHAAR': ids.append((f,i))
print(ids)
D=['0123456789','1234067895','2340178956','3401289567','4012395678','5987604321','6598710432','7659821043','8765932104','9876543210']
P=['0123456789','1576283094','5803796142','8916043527','9453126870','4286573901','2793806415','7046913258']
def verhoeff(d):
    c=0
    for i,x in enumerate(reversed(d)): c=int(D[c][int(P[i%8][int(x)])])
    return c==0
if ids:
    rx=re.compile(ids[0][1]['regex']); r=random.Random(20261122); N=500000; n=0; ex=None
    for _ in range(N):
        h='%012x'%r.randrange(0x01a201d84946-86400000,0x01a201d84946+86400000)+'7%03x'%r.getrandbits(12)+'%016x'%((r.getrandbits(62))|(1<<63))
        u='-'.join((h[:8],h[8:12],h[12:16],h[16:20],h[20:]))
        for m in rx.finditer(u):
            d=re.sub('[^0-9]','',m.group())
            if verhoeff(d):
                n+=1; ex=ex or (u,m.group()); break
    print('random UUIDv7 ids flagged: %d of %d = %.4f%%; example %s' % (n,N,100*n/N,ex))