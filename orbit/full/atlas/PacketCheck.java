import app.vela.device.watch.WatchNav;
import app.vela.device.watch.WatchRoads;
import app.vela.core.model.LatLng;
import app.vela.RideMapKt;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

class PacketCheck {
    public static void main(String[] args)throws Exception {
        var in=ByteBuffer.wrap(Files.readAllBytes(Path.of(args[0]))).order(ByteOrder.LITTLE_ENDIAN);
        var lines=new ArrayList<WatchRoads.Line>();
        var sent=new ArrayList<byte[]>();
        int fixes=0, arrows=0;
        while(in.hasRemaining()){
            int len=in.get()&255;
            byte[] p=new byte[len];
            in.get(p);
            in.position(in.position()+128-len);
            var b=ByteBuffer.wrap(p).order(ByteOrder.LITTLE_ENDIAN);
            b.position(4);
            switch(p[2]){
                case 'G','J' -> sent.add(p);
                case 'H' -> {
                    sent.add(p);b.get();
                    while(b.hasRemaining()){
                        int n=b.get(),f=b.get();
                        var pts=new ArrayList<int[]>();
                        for(int i=0;i<n;i++)pts.add(new int[]{b.getShort(),b.getShort()});
                        lines.add(new WatchRoads.Line((f&1)!=0,pts,(f&2)!=0));
                        if((f&2)!=0) arrows++;
                    }
                }
                case 'S' -> {
                    int x=b.getInt(16),y=b.getInt(20);
                    var loc=new LatLng(4.175+y/111320.,73.51+x/110980.);
                    var tail=RideMapKt.ridePosition(loc,p[36]&255);
                    var state=new WatchNav.State(p[4],p[5],b.getShort(6),0,0,10*b.getShort(11),b.getShort(13),0,x,y,b.getShort(24)&65535,1);
                    assert Arrays.equals(WatchNav.INSTANCE.state(p[3],state),Arrays.copyOf(p,28));
                    assert Arrays.equals(tail,Arrays.copyOfRange(p,28,37));
                    fixes++;
                }
            }
        }
        int i=0;
        for(var pair:WatchRoads.INSTANCE.parts(1,new WatchRoads.Set(new int[]{0,0},lines))){
            byte[] p=sent.get(i++);
            assert Arrays.equals(p,WatchNav.INSTANCE.msg(pair.getFirst(),p[3],pair.getSecond()));
        }
        assert i==sent.size() && arrows>0 && fixes>=3;
        System.out.printf("Matched %d street packets, %d one-way lines and %d position packets%n",i,arrows,fixes);
    }
}
