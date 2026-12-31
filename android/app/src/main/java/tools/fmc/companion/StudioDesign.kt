package tools.fmc.companion

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

internal val amber=Color(0xffff9f0a)
@Composable internal fun StudioSearch(value:String, hint:String, set:(String)->Unit){
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(panel).padding(horizontal=10.dp).heightIn(min=44.dp),
        verticalAlignment=Alignment.CenterVertically){
        Icon(Icons.Default.Search,null,Modifier.size(21.dp),tint=muted)
        BasicTextField(value,set,Modifier.weight(1f).padding(horizontal=6.dp,vertical=10.dp),singleLine=true,
            cursorBrush=SolidColor(amber),textStyle=MaterialTheme.typography.bodyLarge.copy(color=Color.White),
            decorationBox={inner->Box{if(value.isEmpty())Text(hint,color=muted);inner()}})
        if(value.isNotEmpty())Text("Clear",Modifier.clickable{set("")}.padding(6.dp),color=amber,fontSize=14.sp)
    }
}

@Composable internal fun StudioDock(nav:Nav,pending:Int){
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(18.dp,7.dp)
        .clip(CircleShape).background(Color(0xff1c1c1e)).border(1.dp,Color(0xff353538),CircleShape).padding(5.dp)){
        listOf(1,0,3,2).forEach{tab->
            val selected=nav.tab==tab
            val tint=if(selected)amber else Color(0xffc1c1c6)
            Column(Modifier.weight(1f).clip(CircleShape).background(if(selected)Color(0xff333336) else Color.Transparent)
                .clickable{nav.tab=tab;nav.root()}.padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally){
                BadgedBox({if(tab==2 && pending>0)androidx.compose.material3.Badge{Text("$pending")}}){
                    if(tab==0) Canvas(Modifier.size(24.dp)){
                        val w=size.width
                        drawCircle(tint,w*.41f,style=androidx.compose.ui.graphics.drawscope.Stroke(w*.075f))
                        drawLine(tint,center,center.copy(y=w*.26f),w*.074f,StrokeCap.Round)
                        drawLine(tint,center,center.copy(x=w*.68f,y=w*.59f),w*.074f,StrokeCap.Round)
                    }else if(tab==3)Canvas(Modifier.size(24.dp)){val w=size.width;drawPath(Path().apply{moveTo(w*.87f,w*.1f);lineTo(w*.57f,w*.91f);lineTo(w*.44f,w*.55f);lineTo(w*.08f,w*.42f);close()},tint)}else Icon(painterResource(if(tab==1)R.drawable.ic_watch else R.drawable.ic_apps),null,Modifier.size(24.dp),tint=tint)
                }
                Text(when(tab){1->"My Watch";0->"Face Gallery";3->"Ride";else->"Apps"},color=tint,fontWeight=FontWeight.Medium,fontSize=10.sp,maxLines=1)
            }
        }
    }
}

@Composable internal fun GalleryFeature(faces:List<Watchface>,sort:Int,open:(String)->Unit,choose:(Int)->Unit){
    val labels=listOf("New Watch Faces","Popular Faces","Most Downloaded")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp))
        .background(Brush.verticalGradient(listOf(Color(0xff56788f),Color(0xff233644),panel)))
        .clickable{open(faces.first().id)}.padding(16.dp)){
        Text(labels[sort],fontSize=22.sp,fontWeight=FontWeight.Bold)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical=17.dp),contentAlignment=Alignment.Center){
            val side=minOf(148.dp,maxWidth*.47f)
            listOf(1,2,0).forEach{i->faces.getOrNull(i)?.let{face->
                val x=when(i){1->-.59f;2->.59f;else->0f}
                FacePreview(face.thumbURL,Modifier.offset(x=side*x).size(if(i==0)side else side*.77f)
                    .border(3.dp,Color(0xff585b60),CircleShape).padding(3.dp).clip(CircleShape).clickable{open(face.id)})
            }}
        }
        Text(faces.first().name,Modifier.align(Alignment.CenterHorizontally),fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        labels.forEachIndexed{i,label->if(i!=sort){
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(panel).clickable{choose(i)}.padding(14.dp)){
                Text(when(i){0->"Newest";1->"Popular";else->"Top downloads"},fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                Text("Browse  ›",color=amber,fontSize=14.sp)
            }
        }}
    }
    Text("Explore faces",fontWeight=FontWeight.Bold,fontSize=21.sp)
}

private val features=listOf("Direct pairing","Watch calls","Orbit Music","OrbitRide","Rambler","Reminders & quiet hours","Widgets","Software Update")
@Composable internal fun WatchLinks(query:String,select:(String)->Unit){
    val colors=listOf(0xff2582ff,0xff31c765,0xffff355a,0xff3277ed,0xff9543eb,0xffff761a,0xff3da7de,0xff77777e)
    val marks=listOf("ᛒ","☎","♫","➤","≋","✓","⁙","↓")
    val results=features.indices.filter{features[it].contains(query.trim(),true)}
    if(results.isEmpty())Text("No matching controls",Modifier.padding(20.dp),color=muted)
    results.chunked(4).forEach{rows->
        Column(Modifier.padding(horizontal=16.dp,vertical=7.dp).clip(RoundedCornerShape(16.dp)).background(panel)){
            rows.forEachIndexed{index,i->
                if(index>0)HorizontalDivider(Modifier.padding(start=61.dp),color=Color(0xff38383b))
                Row(Modifier.fillMaxWidth().clickable{select(features[i])}.padding(14.dp,10.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(13.dp)){
                    Box(Modifier.size(32.dp).background(Color(colors[i]),CircleShape),contentAlignment=Alignment.Center){
                        if(i==0 || i==6)Icon(painterResource(if(i==0)R.drawable.ic_watch else R.drawable.ic_apps),null,Modifier.size(19.dp),tint=Color.White)
                        else Text(marks[i],fontSize=19.sp,color=Color.White)
                    }
                    Text(features[i],Modifier.weight(1f),fontSize=16.sp)
                    if(i==7)Text(AppUpdate.available?.name?:BuildConfig.VERSION_NAME,color=if(AppUpdate.available==null)muted else amber,fontSize=14.sp)
                    Text("›",color=muted,fontSize=22.sp)
                }
            }
        }
    }
}
