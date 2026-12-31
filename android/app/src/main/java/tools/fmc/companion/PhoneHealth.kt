package tools.fmc.companion

import android.app.Activity
import android.content.pm.PackageManager
import android.health.connect.*
import android.health.connect.datatypes.*
import android.os.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.*

class HealthPrivacy:Activity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        setContentView(android.widget.TextView(this).apply{
            setPadding(48,150,48,48)
            textSize=18f
            text="Orbit Studio · Health\n\nOptional Health Connect reads show today’s activity, oxygen and pulse, plus your latest sleep. Phone records are displayed in memory only. Manage permissions in Android Health Connect.\n\nWhen you enable watch sync, only your latest watch snapshot is kept in local app storage for that watch. Clear it in Health. Orbit does not upload these readings."
        })
    }
}
@androidx.annotation.RequiresApi(34)
@Composable internal fun PhoneHealth(minute:Long){
    val c=LocalContext.current
    val manager=remember{runCatching{c.getSystemService(HealthConnectManager::class.java)}.getOrNull()}?:return
    val perms=remember{listOf("STEPS","ACTIVE_CALORIES_BURNED","HEART_RATE","OXYGEN_SATURATION","SLEEP","EXERCISE").map{"android.permission.health.READ_$it"}.toTypedArray()}
    val labels=listOf("Steps","Active energy","Heart rate","Blood oxygen","Latest sleep","Last exercise")
    var refresh by remember{mutableIntStateOf(0)}
    val ask=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){refresh++}
    val values=remember{mutableStateMapOf<Int,String>()}
    DisposableEffect(minute,refresh){
        var active=true
        values.clear()
        val end=Instant.now()
        val start=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        fun <T:android.health.connect.datatypes.Record> read(i:Int,cls:Class<T>,display:(List<T>)->String?){
            if(c.checkSelfPermission(perms[i])!=PackageManager.PERMISSION_GRANTED)return
            values[i]="Reading…"
            runCatching {
                val range=TimeInstantRangeFilter.Builder().setStartTime(if(i==4)end.minusSeconds(86400) else start).setEndTime(end).build()
                val query=ReadRecordsRequestUsingFilters.Builder(cls).setTimeRangeFilter(range).setPageSize(1000).build()
                manager.readRecords(query,c.mainExecutor,object:OutcomeReceiver<ReadRecordsResponse<T>,HealthConnectException>{
                    override fun onResult(result:ReadRecordsResponse<T>){
                        if(active)values[i]=if(result.nextPageToken!=-1L)"Too many records" else display(result.records)?:"No data"
                    }
                    override fun onError(error:HealthConnectException){if(active)values[i]="Unavailable"}
                })
            }.onFailure{values[i]="Unavailable"}
        }
        read(0,StepsRecord::class.java){rows-> rows.groupBy{it.metadata.dataOrigin.packageName}.values.maxOfOrNull{it.sumOf{r->r.count}}?.toString()}
        read(1,ActiveCaloriesBurnedRecord::class.java){rows->rows.groupBy{it.metadata.dataOrigin.packageName}.values.maxOfOrNull{it.sumOf{r->r.energy.inCalories}}?.let{"${(it/1000).toInt()} kcal"}}
        read(2,HeartRateRecord::class.java){it.flatMap{r->r.samples}.maxByOrNull{r->r.time}?.let{"${it.beatsPerMinute} bpm"}}
        read(3,OxygenSaturationRecord::class.java){it.maxByOrNull{r->r.time}?.let{"${it.percentage.value.toInt()}%"}}
        read(4,SleepSessionRecord::class.java){it.maxByOrNull{r->r.endTime}?.let{Duration.between(it.startTime,it.endTime).toMinutes().let{n->"${n/60} h ${n%60} min"}}}
        read(5,ExerciseSessionRecord::class.java){it.maxByOrNull{r->r.endTime}?.let{"${Duration.between(it.startTime,it.endTime).toMinutes()} min"}}
        onDispose{active=false}
    }
    Tile("Health Connect","Optional phone records · Today and sleep sessions from the past 24 hours. Steps and energy use the largest single source total.",Modifier.fillMaxWidth()){
        Row{
            TextButton({ask.launch(perms)}){Text("Allow records")}
            TextButton({refresh++}){Text("Refresh")}
        }
    }
    labels.indices.chunked(2).forEach{pair->
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
            pair.forEach{i->Tile(labels[i],values[i]?:"No access",Modifier.weight(1f))}
        }
    }
}
