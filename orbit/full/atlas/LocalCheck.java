import tools.fmc.companion.LocalRoads;
import tools.fmc.companion.LocalSegment;
import app.vela.core.data.naming.RoadNameTiles;
import java.nio.file.*;
import java.util.zip.CRC32;
import java.nio.*;
import org.json.*;
class LocalCheck {
    static final double lat=4.1755,lon=73.5095;
    static JSONObject way(String tag,double y) {
        return new JSONObject().put("tags",new JSONObject().put("oneway",tag).put("highway","residential"))
            .put("geometry",new JSONArray().put(new JSONObject().put("lat",y).put("lon",lon-.01))
            .put(new JSONObject().put("lat",y).put("lon",lon+.01)));
    }
    static void check(boolean v){if(!v) throw new AssertionError();}
    static void output(LocalRoads roads,String name) throws Exception{
        byte[] data=roads.encode();
        check(data.length==16+roads.getSegments().size()*9);
        Files.write(Path.of("/tmp/"+name+".roads"),data);
    }
    public static void main(String[] args) throws Exception{
        var roads=new LocalRoads(lat,lon,1000);
        var ways=new JSONArray().put(way("yes",lat)).put(way("-1",lat+.0006)).put(way("no",lat+.0012)).put(way("reversible",lat+.0018)).put(way("yes",lat+.01));
        var excluded=way("yes",lat-.0005);
        excluded.getJSONObject("tags").put("access","private");
        ways.put(excluded);
        roads.read(new JSONObject().put("elements",ways));
        var s=roads.getSegments();
        check(s.size()==4 && s.get(0).getX()==-250 && s.get(0).getU()==250 && s.get(0).getDirection()==1);
        check(s.get(1).getX()==250 && s.get(1).getU()==-250 && s.get(1).getDirection()==1);
        check(s.get(2).getDirection()==2 && s.get(3).getDirection()==0);
        output(roads,"Directions10");
        var m=new LocalRoads(lat,lon,1000);
        var reader=RoadNameTiles.INSTANCE;
        for(int y=8001;y<=8002;y++){
            var raw=Files.readAllBytes(Path.of("/tmp/male_11537_"+y+".pbf"));
            for(var road:reader.decodeRoads(raw,14,11537,y)){
                if(!java.util.Set.of("motorway","trunk","primary","secondary","tertiary","minor","service").contains(road.getCls()))continue;
                var points=road.getPoints();
                for(int i=1;i<points.size();i++){
                    var a=points.get(i-1);var b=points.get(i);
                    m.tile(a.getLat(),a.getLng(),b.getLat(),b.getLng(),road.getOrbitDirection());
                }
            }
        }
        var count=m.getSegments().stream().filter(r->r.getDirection()==1).count();
        check(count>0);
        for(var item:m.getSegments())check(Math.abs(item.getX())<=250 && Math.abs(item.getY())<=250 && Math.abs(item.getU())<=250 && Math.abs(item.getV())<=250);
        output(m,"Male10");
        System.out.println("PASS bounds, restricted, forward, reversed, explicit two-way, unknown, length. Male 1km: "+m.getSegments().size()+" segments, "+count+" one-way");
    }
}
