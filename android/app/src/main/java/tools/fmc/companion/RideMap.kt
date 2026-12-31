package tools.fmc.companion

import android.content.*
import android.net.Uri
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import kotlin.math.*

private val tiles=Semaphore(2)
private fun project(p:Geo,z:Int):Offset{
    val n=256.0*(1 shl z)
    return Offset(((p.lon+180)/360*n).toFloat(),((1-asinh(tan(Math.toRadians(p.lat.coerceIn(-85.05,85.05))))/PI)*n/2).toFloat())
}
private fun inverse(p:Offset,z:Int):Geo{
    val n=256.0*(1 shl z)
    return Geo(Math.toDegrees(atan(sinh(PI*(1-2*(p.y/n).coerceIn(0.0,1.0))))),(p.x/n*360-180).coerceIn(-180.0,180.0))
}
private suspend fun tile(c:Context,z:Int,x:Int,y:Int)=withContext(Dispatchers.IO){
    tiles.withPermit{
        val dir=File(c.cacheDir,"ride-tiles").apply{mkdirs()}
        val file=File(dir,"$z-$x-$y.png")
        if(!file.exists() || System.currentTimeMillis()-file.lastModified()>7L*86400000){
            try{
                val (code,bytes)=fetch("https://tile.openstreetmap.org/$z/$x/$y.png",max=512000,headers=rideHeaders)
                if(code==200 && bytes.size<=512000){
                    val tmp=File.createTempFile("map",".tmp",dir)
                    tmp.writeBytes(bytes);tmp.renameTo(file)
                    if(x%9==0)dir.listFiles()?.filter{it.lastModified()<System.currentTimeMillis()-8L*86400000}?.forEach{it.delete()}
                }
            }catch(e:CancellationException){throw e}catch(_:Exception){}
        }
        BitmapFactory.decodeFile(file.path)?.asImageBitmap()
    }
}
@Composable internal fun RideMap(road:Road?,here:Geo?,target:Geo?,pick:(Geo)->Unit){
    val c=LocalContext.current
    var zoom by remember(road){mutableIntStateOf(if(road==null)15 else (log2(30000000.0/road.left.first().coerceAtLeast(20.0))).toInt().coerceIn(3,17))}
    var focus by remember(road,target){mutableStateOf<Geo?>(null)}
    val base=focus?:if(RouteSession.active)here else road?.points?.get(road.points.size/2)?:target?:here
    if(base==null)return
    val mid=project(base,zoom)
    val scale=androidx.compose.ui.platform.LocalDensity.current.density*.76f
    BoxWithConstraints(Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(20.dp)).background(panel)){
        val w=constraints.maxWidth;val h=constraints.maxHeight
        val center=Offset(w/2f,h/2f)
        val updated by rememberUpdatedState(mid)
        val end by rememberUpdatedState(pick)
        Box(Modifier.matchParentSize().pointerInput(zoom){
            detectDragGestures{change,d->change.consume();focus=inverse(updated-d/scale,zoom)}
        }.pointerInput(zoom){detectTapGestures(onLongPress={end(inverse(updated+(it-center)/scale,zoom))})}){
            val low=mid-center/scale
            val high=mid+center/scale
            for(x in floor(low.x/256).toInt()..floor(high.x/256).toInt())for(y in floor(low.y/256).toInt()..floor(high.y/256).toInt()){
                if(x !in 0 until (1 shl zoom)||y !in 0 until (1 shl zoom))continue
                key(x,y,zoom){
                    val image by produceState<ImageBitmap?>(null){value=tile(c,zoom,x,y)}
                    image?.let{img->Canvas(Modifier.matchParentSize()){
                        drawImage(img,dstOffset=IntOffset(((x*256-low.x)*scale).roundToInt(),((y*256-low.y)*scale).roundToInt()),dstSize=IntSize(ceil(256*scale).toInt()+1,ceil(256*scale).toInt()+1))
                    }}
                }
            }
            Canvas(Modifier.matchParentSize()){
                fun loc(p:Geo)=center+(project(p,zoom)-mid)*scale
                if(road!=null){
                    val path=Path()
                    road.points.forEachIndexed{i,p->val a=loc(p);if(i==0)path.moveTo(a.x,a.y)else path.lineTo(a.x,a.y)}
                    drawPath(path,Color.White,style=androidx.compose.ui.graphics.drawscope.Stroke(7.dp.toPx()))
                    drawPath(path,Color(0xff1765fa),style=androidx.compose.ui.graphics.drawscope.Stroke(4.dp.toPx()))
                }
                fun mark(p:Geo,color:Color){drawCircle(Color.White,9.dp.toPx(),loc(p));drawCircle(color,6.dp.toPx(),loc(p))}
                here?.let{mark(it,Color(0xff1685fc))}
                (road?.end?.pt?:target)?.let{mark(it,Color(0xffea392a))}
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color.Black.copy(.85f),RoundedCornerShape(16.dp))){
            TextButton({zoom=(zoom+1).coerceAtMost(18)}){Text("+",fontSize=20.sp)}
            TextButton({zoom=(zoom-1).coerceAtLeast(2)}){Text("−",fontSize=20.sp)}
            TextButton({focus=null}){Text("Reset")}
        }
        Row(Modifier.align(Alignment.BottomStart).background(Color.Black.copy(.86f)).padding(5.dp)){
            Text("© OpenStreetMap contributors",Modifier.clickable{c.openOrbit(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright")))},fontSize=11.sp)
            Text("  ·  Fix map",Modifier.clickable{c.openOrbit(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/fixthemap")))},fontSize=11.sp,color=amber)
        }
    }
}
