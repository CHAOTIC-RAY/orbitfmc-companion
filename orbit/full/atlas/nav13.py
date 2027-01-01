from geo13 import *
from shapely.geometry import LineString,box,Point
import json
from struct import pack
frames=[]
def tx(k,b,name=''):
 frames.append([(b'n1'+k.encode()+bytes([len(frames)%256])+b).hex(),name])
def points(p):return b''.join(pack('<hh',round(x),round(y)) for x,y in p)
route=[(-125,31),(521,-38),(528,-2)]
tx('B',pack('<BHBH',1,len(route),1,342))
tx('R',pack('<BHB',1,0,len(route))+points(route))
tx('E',pack('<BH',1,len(route)))
tx('G',pack('<Bii',1,0,0))
lines={}
for n,c,o,p in roads:
 g=LineString(p).intersection(box(-480,-720,1250,720)).simplify(4)
 for l in getattr(g,'geoms',[g]):
  if l.length<4:continue
  a=list(l.coords)
  if o==-1:a.reverse()
  for i in range(0,len(a)-1,29):
   pts=a[i:i+30];f=int(c in ('primary','secondary','trunk','motorway'))+2*int(abs(o)==1)
   lines[bytes([len(pts),f])+points(pts)]=(l.distance(Point(403,-23)),len(pts))
buf=b'\1';cnt=tot=0
for row,(dist,n) in sorted(lines.items(),key=lambda x:x[1]):
 if tot+n>1150 or cnt>=230:break
 if len(buf)+len(row)>124:tx('H',buf);buf=b'\1'
 buf+=row;cnt+=1;tot+=n
tx('H',buf)
tx('J',pack('<BHH',1,cnt,tot))
tx('T',b'Sosun Magu')
for x,y,speed,t,name in [(270,-11,26,92,'approach'),(401,-25,18,57,'turn'),(475,-33,12,37,'near')]:
 d=round((521-x)*1.006)
 tx('S',pack('<BBHBHHHBiiHHiiB',113,3,d,0,0,round((d+37)/10),t,0,x,y,round(math.atan2(996,-106)*65536/math.tau),1,round((73.51+x/110980)*1e7),round((4.175+y/111320)*1e7),speed),name)
print(cnt,tot,len(frames))
json.dump(frames,open('nav13.json','w'))

with open('pkt13','wb') as out:
 for h,name in frames:
  packet=bytes.fromhex(h)
  assert len(packet)<=128
  out.write(bytes([len(packet)])+packet.ljust(128,b'\0'))
