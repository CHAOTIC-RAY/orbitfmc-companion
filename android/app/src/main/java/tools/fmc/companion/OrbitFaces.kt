package tools.fmc.companion

import android.graphics.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import tools.fmc.companion.wire.OrbitZip
import tools.fmc.companion.wire.faceName
import java.security.MessageDigest

private fun Bitmap.argb()=IntArray(width*height).also{getPixels(it,0,width,0,0,width,height)}

private class Design(photo:Bitmap?,val top:Int,accent:Int,val satin:Boolean) {
    private val bg=Bitmap.createBitmap(466,466,Bitmap.Config.ARGB_8888)
    private val digits=List(10){ i ->
        if(satin) metal(i) else Bitmap.createBitmap(68,90,Bitmap.Config.ARGB_8888).also {
            val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface=Typeface.create("sans-serif",Typeface.BOLD)
                textSize=84f
                textAlign=Paint.Align.CENTER
                color=Color.WHITE
            }
            Canvas(it).drawText(i.toString(),34f,45f-(p.ascent()+p.descent())/2,p)
        }
    }
    private fun metal(n:Int):Bitmap {
        val b=Bitmap.createBitmap(150,150,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            style=Paint.Style.STROKE
            strokeWidth=3f
            strokeCap=Paint.Cap.ROUND
            shader=LinearGradient(8f,11f,132f,142f,intArrayOf(0xff858486.toInt(),Color.WHITE,0xff746e69.toInt(),Color.WHITE),null,Shader.TileMode.CLAMP)
        }
        if(n==0){
            c.drawArc(4f,4f,146f,146f,90f,180f,true,p)
            c.drawArc(4f,4f,146f,146f,-90f,180f,true,p)
        }else{
            p.textSize=184f
            p.typeface=Typeface.create("sans-serif",Typeface.NORMAL)
            val path=Path()
            p.getTextPath(n.toString(),0,1,0f,0f,path)
            val bounds=RectF()
            path.computeBounds(bounds,true)
            path.transform(Matrix().apply{setRectToRect(bounds,RectF(if(n==1)33f else 8f,5f,if(n==1)117f else 142f,145f),Matrix.ScaleToFit.FILL)})
            c.drawPath(path,p)
        }
        return b
    }
    val preview:Bitmap
    init {
        val c=Canvas(bg)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if(photo==null){
            paint.shader=RadialGradient(130f,36f,420f,accent,Color.BLACK,Shader.TileMode.CLAMP)
            c.drawPaint(paint)
            paint.shader=null
        } else {
            val x=photo.width/2
            val y=photo.height/2
            val r=minOf(x,y)
            c.drawBitmap(photo,Rect(x-r,y-r,x+r,y+r),Rect(0,0,466,466),paint)
        }
        if(!satin){
        paint.color=0x85000000.toInt()
        c.drawRoundRect(62f,top-10f,404f,top+100f,54f,54f,paint)
        paint.color=accent
        for (dy in listOf(30,60)) c.drawCircle(233f,(top+dy).toFloat(),7f,paint)
        }
        preview=bg.copy(Bitmap.Config.ARGB_8888,true)
        val canvas=Canvas(preview)
        listOf(1,0,0,9).forEachIndexed { i,n ->
            if(satin)canvas.drawBitmap(digits[n],(81+154*(i%2)).toFloat(),OrbitZip.stackedY(top,i).toFloat(),null)
            else canvas.drawBitmap(digits[n],OrbitZip.positions[i].toFloat(),top.toFloat(),null)
        }
    }
    fun build(name:String)=OrbitZip.create(name,top,Bitmap.createScaledBitmap(preview,270,270,true).argb(),
        bg.argb(),digits.map { it.argb() },satin)
}

@Composable
internal fun OrbitFaces(model:AppModel,close:()->Unit) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var imported by remember { mutableStateOf<ByteArray?>(null) }
    var name by remember { mutableStateOf("Orbit") }
    var top by remember { mutableIntStateOf(188) }
    var color by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var satin by remember { mutableStateOf(false) }
    val design=remember(photo,top,color,satin){Design(photo,top,listOf(0xff389bff,0xffff642c,0xff36da91,0xffb583ff)[color].toInt(),satin)}
    fun task(block:suspend ()->String){
        if(busy)return
        busy=true
        note="Working…"
        scope.launch {
            try {note=block()} catch(e:CancellationException){throw e}
            catch(e:Exception){note=e.message?:"Check the selected file"}
            finally {busy=false}
        }
    }
    fun dial()=imported?:design.build(name.trim())
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri ->
        if(uri!=null)task{
            photo=withContext(Dispatchers.IO){
                fun decode(o:BitmapFactory.Options)=requireNotNull(ctx.contentResolver.openInputStream(uri)).use{BitmapFactory.decodeStream(it,null,o)}
                val o=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                decode(o)
                require(minOf(o.outWidth,o.outHeight)>1){"Choose a photo"}
                o.inJustDecodeBounds=false
                o.inSampleSize=1
                while(maxOf(o.outWidth,o.outHeight)/o.inSampleSize>1536)o.inSampleSize*=2
                requireNotNull(decode(o)){"Cannot read photo"}
            }
            ""
        }
    }
    val load=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri ->
        if(uri!=null)task{
            imported=null
            val (bin,raw)=withContext(Dispatchers.IO){requireNotNull(ctx.contentResolver.openInputStream(uri)).use{OrbitZip.read(it)}}
            if(raw==null){imported=bin;"Face checks passed"}else{
                val m=org.json.JSONObject(requireNotNull(bin).decodeToString())
                val d=m.getJSONObject("device")
                val r=d.getJSONArray("resolution")
                require(m.getString("schema")=="fmc-watchface-manifest/v2" && d.getString("target")=="cmf-watch-pro-2" &&
                    r.getInt(0)==466 && r.getInt(1)==466 && m.getJSONObject("background").optString("photoAsset")=="assets/background_photo.png"){"Unsupported project"}
                photo=withContext(Dispatchers.Default){
                    val o=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(raw,0,raw.size,o)
                    require(o.outWidth in 2..2048 && o.outHeight in 2..2048)
                    requireNotNull(BitmapFactory.decodeByteArray(raw,0,raw.size))
                }
                name=m.optJSONObject("metadata")?.optString("name").orEmpty().replace(Regex("[^A-Za-z0-9 _-]"),"").take(15).trim().ifEmpty{"Orbit"}
                top=188;satin=true
                "Converted to a live digital clock. Original animation, layers and always-on effects are omitted."
            }
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri ->
        if(uri!=null)task{
            withContext(Dispatchers.IO){
                val zip=OrbitZip.pack(dial())
                requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).use{it.write(zip)}
            }
            "ZIP saved"
        }
    }
    val upload=withBluetooth {
        task{
            val bin=withContext(Dispatchers.Default){dial()}
            val id=MessageDigest.getInstance("SHA-256").digest(bin).joinToString(""){"%02x".format(it)}
            installFaceOnWatch(ctx,model.store,bin,"orbit-$id",requireNotNull(faceName(bin)),
                pick={error("No free slot. Remove a custom face first.")}) { p->scope.launch{if(busy)note="Sending $p%"} }
            "Face sent"
        }
    }
    val title=imported?.let{faceName(it)}?:name.trim()
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Send to watch?")},
        text={Text("Install $title on your CMF Watch Pro 2? Use only trusted faces. This will change your active dial.")},
        dismissButton={TextButton({confirm=false}){Text("Cancel")}},
        confirmButton={Button({confirm=false;upload()}){Text("Install")}})
    AlertDialog(onDismissRequest={if(!busy)close()},title={Text("Face Studio")},
        text={
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
                if(imported==null){
                    Image(design.preview.asImageBitmap(),"Clock preview",Modifier.size(174.dp).clip(CircleShape))
                    Row {
                        TextButton({pick.launch("image/*")},enabled=!busy){Text("Photo")}
                        TextButton({photo=null;satin=false},enabled=!busy){Text("Gradient")}
                        TextButton({color=(color+1)%4},enabled=!busy){Text("Colour")}
                    }
                    Row {
                        listOf("Top","Middle","Low").forEachIndexed{i,label->
                            TextButton({top=listOf(100,188,276)[i]},enabled=!busy){Text(label)}
                        }
                    }
                    OutlinedTextField(name,{if(it.matches(Regex("[A-Za-z0-9 _-]{0,15}")))name=it},
                        enabled=!busy,singleLine=true,label={Text("Face name")})
                }else{
                    Text("Imported • $title")
                    TextButton({imported=null;note=""},enabled=!busy){Text("Return to editor")}
                }
                Row {
                    TextButton({load.launch(arrayOf("*/*"))},enabled=!busy){Text("Open ZIP")}
                    TextButton({save.launch("Orbit-Face.zip")},enabled=!busy && title.isNotBlank()){Text("Save ZIP")}
                }
                Text(note.ifBlank{"Watch Pro 2 • ZIP with one compiled face, up to 4 MiB"},style=MaterialTheme.typography.bodySmall)
            }
        },confirmButton={Button({confirm=true},enabled=!busy && title.isNotBlank()){Text("Send to watch")}},
        dismissButton={TextButton(close,enabled=!busy){Text("Close")}})
}
