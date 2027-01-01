import java.nio.file.*;
import java.nio.charset.*;
import java.util.*;
import org.json.*;
import tools.fmc.companion.StockWeatherKt;
import tools.fmc.companion.wire.*;
class Weather9{
 static List<Integer> same(int value){return Collections.nCopies(24,value);}
 public static void main(String[] args)throws Exception{
    var time=java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.of("Indian/Maldives")).toEpochSecond();
    var data=new JSONObject().put("current",new JSONObject().put("temperature_2m",29).put("weather_code",0))
       .put("daily",new JSONObject().put("weather_code",same(1)).put("temperature_2m_max",same(32)).put("temperature_2m_min",same(26)).put("sunrise",List.of(time+21600)).put("sunset",List.of(time+64800)))
       .put("hourly",new JSONObject().put("temperature_2m",same(28)).put("weather_code",same(1)));
    var b=StockWeatherKt.stockForecast("Malé",data,27);
    assert b.length==199 && b[0]==1 && b[5]==0 && b[6]==27 && (b[1]&255)==129 && (b[109]&255)==128;
    var longName=StockWeatherKt.stockForecast("é".repeat(26),data,null);
    assert new String(longName,111,31,StandardCharsets.UTF_8).equals("é".repeat(15)+"\0");
    var key=new byte[16];
    var frames=StockKt.stockFrames(0xffff906bL,b,key,244,null);
    assert frames.size()==1 && frames.get(0).length<=244;
    var parsed=new StockParser().feed(frames.get(0),key);
    assert parsed.getFirst()==0xffff906bL && Arrays.equals(parsed.getSecond(),b);
    Files.write(Path.of("/tmp/wx9.bin"),b);
    System.out.println("PASS weather, UTF8 cut, hourly, AQI, BLE round trip");
 }
}
