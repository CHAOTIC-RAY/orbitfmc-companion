package tools.fmc.companion

import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*
import org.json.*

internal data class Geo(val lat:Double,val lon:Double){
    init { require(lat in -90.0..90.0 && lon in -180.0..180.0) }
    fun dist(b:Geo):Double{
        val y=Math.toRadians(b.lat-lat)
        val x=Math.toRadians(b.lon-lon)
        val h=sin(y/2).pow(2)+cos(Math.toRadians(lat))*cos(Math.toRadians(b.lat))*sin(x/2).pow(2)
        return 12742000*asin(sqrt(h.coerceIn(0.0,1.0)))
    }
    fun pair()="$lon,$lat"
}
internal fun coordinates(s:String):Geo?=runCatching{
    val p=s.split(",");require(p.size==2);Geo(p[0].trim().toDouble(),p[1].trim().toDouble())
}.getOrNull()
internal data class RidePlace(val name:String,val pt:Geo)
internal data class Turn(val label:String,val arrow:Int,val index:Int)
internal data class Road(val points:List<Geo>,val turns:List<Turn>,val seconds:Int,val mode:String,val end:RidePlace){
    val left=DoubleArray(points.size).apply{
        for(i in points.lastIndex-1 downTo 0)this[i]=this[i+1]+points[i].dist(points[i+1])
    }
    fun locate(pt:Geo,start:Int):Fix{
        var best=Double.MAX_VALUE
        var idx=start
        var remaining=left[start]
        val factor=cos(Math.toRadians(pt.lat))
        for(i in start until points.lastIndex){
            val a=points[i];val b=points[i+1]
            val x=(b.lon-a.lon)*factor;val y=b.lat-a.lat
            val t=(((pt.lon-a.lon)*factor*x+(pt.lat-a.lat)*y)/(x*x+y*y).coerceAtLeast(1e-20)).coerceIn(0.0,1.0)
            val d=pt.dist(Geo(a.lat+t*y,a.lon+t*(b.lon-a.lon)))
            if(d<best){best=d;idx=i;remaining=left[i]+t*(left[i+1]-left[i])}
            if(best<15 && left[start]-left[i]>500)break
        }
        val next=turns.firstOrNull{it.index>idx && remaining-left[it.index]>5}?:turns.last()
        return Fix(idx,best,remaining,RideCue(next.label,next.arrow,(remaining-left[next.index]).toInt().coerceIn(0,65534)))
    }
}
internal data class Fix(val idx:Int,val offset:Double,val remaining:Double,val cue:RideCue)
internal fun parseRoad(body:String,mode:String,dest:RidePlace):Road{
    val root=JSONObject(body)
    require(root.optString("code")=="Ok"){"No route found for this travel mode."}
    val road=root.getJSONArray("routes").getJSONObject(0)
    val legs=road.getJSONArray("legs")
    val points=mutableListOf<Geo>();val turns=mutableListOf<Turn>()
    for(l in 0 until legs.length()){
        val steps=legs.getJSONObject(l).getJSONArray("steps")
        for(i in 0 until steps.length()){
            val step=steps.getJSONObject(i)
            val m=step.getJSONObject("maneuver")
            val type=m.getString("type")
            val mod=m.optString("modifier").replace("uturn","U-turn")
            val name=step.optString("name")
            val verb=when(type){
                "depart"->"Start";"arrive"->if(l+1==legs.length())"Arrive at "+dest.name else "Reach stop"
                "roundabout","rotary"->"Roundabout"+if(m.has("exit"))" exit "+m.optInt("exit") else ""
                "fork"->"Keep $mod"
                else->if(mod.isBlank()||mod=="straight")"Continue straight" else "Turn $mod"
            }
            val label=verb+if(name.isBlank()||type=="arrive")"" else " onto $name"
            val geom=step.getJSONObject("geometry").getJSONArray("coordinates")
            for(k in 0 until geom.length()){
                val pair=geom.getJSONArray(k);val point=Geo(pair.getDouble(1),pair.getDouble(0))
                if(points.lastOrNull()!=point)points.add(point)
                if(k==0 && (i!=0 || l==0))turns.add(Turn(label,if(type=="arrive" && l+1==legs.length())13 else rideCue(label,"")?.turn?:0,points.lastIndex))
            }
        }
    }
    require(points.size in 2..200000 && turns.isNotEmpty()){"No usable route"}
    return Road(points,turns,road.getDouble("duration").toInt(),mode,dest)
}
internal val rideHeaders=listOf("User-Agent" to "OrbitRide/0.9 (https://github.com/CHAOTIC-RAY/orbitfmc-companion)")
private val limit=Mutex()
internal suspend fun planRoad(from:Geo,to:RidePlace,mode:String,via:Geo?=null):Pair<Road,String> = withContext(Dispatchers.IO){
    require(mode in listOf("car","bike","foot"))
    val coords=listOfNotNull(from,via,to.pt).joinToString(";"){it.pair()}
    val url="https://routing.openstreetmap.de/routed-$mode/route/v1/driving/$coords?steps=true&overview=false&geometries=geojson"
    val (status,data)=limit.withLock{
        delay(1050)
        fetch(url,timeoutMs=18000,max=8000000,headers=rideHeaders)
    }
    require(status==200 && data.size<=8000000){"Route unavailable. Try another destination or mode."}
    val text=data.decodeToString()
    parseRoad(text,mode,to) to text
}
internal fun meters(d:Double)=if(d<1000)"${d.toInt()} m" else "%.1f km".format(d/1000)
