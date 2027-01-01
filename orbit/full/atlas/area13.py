import json,math,struct
from struct import pack
segments=set()
for h,_ in json.load(open('nav13.json')):
 b=bytes.fromhex(h)
 if b[2]!=ord('H'):continue
 i=5
 while i<len(b):
  n,f=b[i:i+2];i+=2
  pts=[(round((x-400)/2),round(y/2)) for x,y in struct.iter_unpack('<hh',b[i:i+n*4])]
  i+=4*n
  for p,q in zip(pts,pts[1:]):
   if p!=q:segments.add(pack('<hhhhB',*p,*q,1 if f&2 else 0))
print(len(segments))
open('area13.bin','wb').write(pack('<iiiHH',41750000,round((73.51+400/110980)*1e7),round(math.cos(math.radians(4.175))*1e6),len(segments),2000)+b''.join(sorted(segments)))
