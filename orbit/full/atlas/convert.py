from pmtiles.reader import all_tiles,MemorySource
from mapbox_vector_tile.Mapbox import vector_tile_pb2 as pb
from collections import Counter
import gzip,math
c=Counter();out=[]
def wgs(x,y):
 return (round((x/16384*360-180)*1e7),round(math.degrees(math.atan(math.sinh(math.pi*(1-2*y/16384))))*1e7))
def signed(n):return n//2 if n%2==0 else -1-n//2
for (z,x,y),data in all_tiles(MemorySource(open("maldives.pmtiles","rb").read())):
 if z!=14:continue
 t=pb.tile();t.ParseFromString(gzip.decompress(data))
 for layer in t.layers:
  if layer.name!='transportation':continue
  e=layer.extent
  for f in layer.features:
   if f.type!=2:continue
   props={layer.keys[k]:layer.values[v].string_value for k,v in zip(f.tags[::2],f.tags[1::2])}
   cl=props.get('class')
   a=b=0;it=iter(f.geometry)
   for cmd in it:
    assert cmd%8 in [1,2]
    for _ in range(cmd//8):
     a+=signed(next(it));b+=signed(next(it))
     if cmd%8==1:
      road=[];out.append((cl,road))
     road.append(wgs(x+a/e,y+b/e))
     c[cl]+=1
print(c,len(out))
import struct
from collections import defaultdict
from shapely import MultiLineString,line_merge
from shapely.geometry import LineString
roads=out
groups=defaultdict(list)
for cl,points in roads:
 if cl not in ('minor','tertiary','secondary','primary'):continue
 pts=[(round((x-700000000)/180),round((y+20000000)/180)) for x,y in points]
 if len(set(pts))<2:continue
 groups[cl!='minor'].append(pts)
blocks=defaultdict(bytearray)
n=0
for major,lines in groups.items():
 for line in line_merge(MultiLineString(lines)).geoms:
  pts=[(round(x),round(y)) for x,y in line.simplify(1.5,preserve_topology=False).coords]
  i=0
  while i<len(pts)-1:
   x0,y0=pts[i];gx=x0//2048;gy=y0//2048
   j=i+1
   while j<min(len(pts),i+126) and max(abs(pts[j][0]-x0),abs(pts[j][1]-y0))<=850:j+=1
   if j==i+1:j+=1
   buf=blocks[gx,gy]
   buf+=struct.pack('<BHH',(major<<7)|(j-i),x0%2048,y0%2048)
   for (x1,y1),(x2,y2) in zip(pts[i:j],pts[i+1:j]):
    dx=x2-x1;dy=y2-y1
    assert max(abs(dx),abs(dy))<1600
    buf+=struct.pack('<bb',dx,dy) if -127<=dx<=127 and -128<=dy<=127 else struct.pack('<Bhh',128,dx,dy)
   n+=j-i-1
   i=j-1
out=bytearray()
for (x,y),b in sorted(blocks.items()):
 out+=struct.pack('<BBH',x,y,len(b))+b
print(len(blocks),n,len(out))
open('mv9.dat','wb').write(out)
