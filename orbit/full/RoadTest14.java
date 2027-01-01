import app.vela.RideStreets;
import java.nio.file.*;
class RoadTest14 {
 public static void main(String[] args)throws Exception{
  byte[] bytes=Files.readAllBytes(Path.of(args[0]));
  var data=new RideStreets(bytes);
  for(double[] pt:new double[][]{{4.175,73.51},{4.214,73.54},{0,0}}){
   var lines=data.around(pt[0],pt[1]);
   int visible=0;
   for(var l:new float[][]{lines.getThin(),lines.getWide()}){
    assert l.length%4==0 && l.length<=24000;
    for(int i=0;i<l.length;i+=4)
     if(Math.abs(l[i]-pt[1]*1e7/180+3888889)<350&&Math.abs(l[i+1]-pt[0]*1e7/180-111111)<275)visible++;
   }
   System.out.println(pt[0]+" "+pt[1]+" visible street segments "+visible);
   assert pt[0]==0? visible==0:visible>20;
  }
  try{new RideStreets(java.util.Arrays.copyOf(bytes,24)).around(4.175,73.51);throw new AssertionError();}catch(RuntimeException expected){}
 }
}
