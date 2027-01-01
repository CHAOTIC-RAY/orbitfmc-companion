import struct
from pathlib import Path
def pack(b):
 out=bytearray()
 while b:
  gx,gy,n=struct.unpack_from('<BBH',b)
  p,b=b[4:4+n],b[4+n:]
  block=bytearray()
  while p:
   m,x,y=struct.unpack_from('<BHH',p)
   assert x<2048 and y<2048
   head=m|(x<<8)|(y<<19)
   block.extend(struct.pack('<I',head))
   assert (m,x,y)==(head&255,(head>>8)&2047,head>>19)
   p=p[5:]
   for i in range(1,m&127):
    count=5 if p[0]==128 else 2
    block+=p[:count];p=p[count:]
  out+=struct.pack('<BBH',gx,gy,len(block))+block
 return out
if __name__=='__main__':
 import sys
 data=pack(Path(sys.argv[1]).read_bytes())
 Path(sys.argv[2]).write_bytes(data)
 print(len(data))
