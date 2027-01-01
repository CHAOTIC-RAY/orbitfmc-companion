import math, json,gzip,collections
from pmtiles.reader import Reader,MemorySource
from mapbox_vector_tile.Mapbox import vector_tile_pb2 as pb
r=Reader(MemorySource(open("full/mv9.pmtiles","rb").read()))
c=collections.Counter()
def tile(lat,lon):return math.floor((lon+180)/360*16384),math.floor(8192*(1-math.asinh(math.tan(math.radians(lat)))/math.pi))
x0,y0=tile(4.18,73.50498)
x1,y1=tile(4.171,73.51402)
for x in range(x0,x1+1):
 for y in range(y0,y1+1):
  b=r.get(14,x,y);print(x,y,len(b));open('/tmp/male_%d_%d.pbf'%(x,y),'wb').write(b)
  t=pb.tile();t.ParseFromString(gzip.decompress(b))
  for layer in t.layers:
   if layer.name!='transportation':continue
   for f in layer.features:
    if f.type!=2:continue
    p={layer.keys[k]:str(layer.values[v]).strip() for k,v in zip(f.tags[::2],f.tags[1::2])}
    if 'minor' in p.get('class',''):c[p.get('oneway')]+=1
print(c)
