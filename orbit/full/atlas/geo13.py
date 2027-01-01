import mapbox_vector_tile as mv,gzip,math
from pmtiles.reader import Reader,MemorySource
r=Reader(MemorySource(open("maldives.pmtiles","rb").read()))
roads=[];names=[];poi=[]
for x in [11537,11538]:
 for y in [8001,8002]:
  b=r.get(14,x,y)
  if not b:continue
  t=mv.decode(gzip.decompress(b))
  for layer,arr in [('transportation',roads),('transportation_name',names),('poi',poi)]:
   e=t[layer]['extent']
   def xy(c):
    lon=((x+c[0]/e)/16384*360-180)
    lat=math.degrees(math.atan(math.sinh(math.pi*(1-2*(y+1-c[1]/e)/16384))))
    return round((lon-73.51)*110980),round((lat-4.175)*111320)
   for f in t[layer]['features']:
    p=f['properties'];g=f['geometry'];cl=p.get('class')
    n=p.get('name:en',p.get('name',''))
    if layer=='poi':
     if g['type']=='Point' and n:arr.append((n,xy(g['coordinates'])))
    elif cl in ['primary','secondary','tertiary','minor','service','trunk','motorway']:
     for line in ([g['coordinates']] if g['type']=='LineString' else g['coordinates']):
      pts=list(map(xy,line));arr.append((n,cl,p.get("oneway",0),pts))
if __name__=='__main__':
 print([v for v in poi if any(k in v[0].lower() for k in ['adk','national museum','rasfannu','sultan park','artificial beach'])])
 print(sorted(set(n for n,c,o,p in names if c!='minor' and c!='service'))[:40])
 print(len(roads),len(names))
