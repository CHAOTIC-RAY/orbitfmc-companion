import app.vela.device.DeviceNavFrame;
import app.vela.device.watch.*;
import java.nio.file.*;
import java.util.*;
import kotlin.Pair;

// Synthetic streets and three fixes for a reproducible firmware replay.
class WatchFrames {
    static int seq;
    static Path dir;
    static void write(byte[] bytes) throws Exception {
        if(bytes.length>128 || (bytes[3]&255)!=seq) throw new AssertionError();
        Files.write(dir.resolve("nav90-"+seq++),bytes);
    }
    static void parts(List<Pair<Character,byte[]>> list) throws Exception {
        for(var p:list) write(WatchNav.INSTANCE.msg(p.getFirst(),seq,p.getSecond()));
    }
    public static void main(String[] args) throws Exception {
        dir=Paths.get(args[0]);
        Files.createDirectories(dir);
        var route=List.of(new int[]{0,0},new int[]{0,240},new int[]{210,240},
                          new int[]{210,520},new int[]{430,520},new int[]{430,700});
        parts(WatchNav.INSTANCE.routeParts(1,route,42));
        var streets=new ArrayList<WatchRoads.Line>();
        for(int i=-4;i<=8;i++) {
            int x=105*i, y=80*i;
            streets.add(new WatchRoads.Line(i%2==0,List.of(new int[]{x,-400},new int[]{x,800})));
            streets.add(new WatchRoads.Line(i%3==0,List.of(new int[]{-420,y},new int[]{840,y})));
        }
        parts(WatchRoads.INSTANCE.parts(1,new WatchRoads.Set(new int[]{0,0},streets)));
        int[][] fixes={{0,40,0,200,6,1},{0,170,0,70,6,1},{80,240,90,130,3,2}};
        for(int[] p:fixes){
            var f=new DeviceNavFrame(true,p[4],p[3],p[5]==1?"Majeedhee Magu":"Orchid Magu",3,210,1130-p[0]-p[1],210,null);
            var state=WatchDrive.INSTANCE.state(f,false,false,true,true,30,new int[]{p[0],p[1]},p[2],p[5],seq>0 && p[1]==40);
            write(WatchNav.INSTANCE.text(seq,WatchDrive.INSTANCE.line(f,"Terminal")));
            write(WatchNav.INSTANCE.state(seq,state));
        }
        var idle=new byte[28];
        idle[0]='n';idle[1]='1';idle[2]='S';idle[3]=(byte)seq;idle[4]=(byte)192;
        write(idle);
        Files.writeString(dir.resolve("nav90-count"),String.valueOf(seq));
    }
}
