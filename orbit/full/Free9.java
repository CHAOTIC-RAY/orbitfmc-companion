import app.vela.device.watch.*;
import java.util.*;
import java.nio.file.*;
class Free9 {
 static int seq=0;
 static void send(byte[] data)throws Exception{
   if(data.length>128)throw new AssertionError();
   Files.write(Path.of("/tmp/nav90-"+seq++),data);
 }
 public static void main(String[]args)throws Exception{
   var nav=WatchNav.INSTANCE;
   for(var part:nav.routeParts(1,List.of(),342))send(nav.msg(part.getFirst(),seq,part.getSecond()));
   var lines=new ArrayList<WatchRoads.Line>();
   for(int i=-4;i<=4;i++){
     lines.add(new WatchRoads.Line(i==0,List.of(new int[]{i*55,-600},new int[]{i*55,600})));
     lines.add(new WatchRoads.Line(i==1,List.of(new int[]{-600,i*70},new int[]{600,i*70})));
   }
   for(var part:WatchRoads.INSTANCE.parts(1,new WatchRoads.Set(new int[]{0,0},lines)))send(nav.msg(part.getFirst(),seq,part.getSecond()));
   send(nav.text(seq,"42 km/h"));
   send(nav.state(seq,new WatchNav.State(81,254,0,0,0,0,0,0,0,0,3800,0)));
   Files.writeString(Path.of("/tmp/nav90-count"),""+seq);
 }
}
