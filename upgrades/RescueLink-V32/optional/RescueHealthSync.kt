package com.rescuelink.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable internal fun SyncedHealthPanel(c:RescueController) {
    val permissions=remember{setOf(HealthPermission.getReadPermission(HeartRateRecord::class),HealthPermission.getReadPermission(OxygenSaturationRecord::class),HealthPermission.getReadPermission(StepsRecord::class))}
    val sdk=remember{runCatching{HealthConnectClient.getSdkStatus(c.activity)}.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)}
    val client=remember(sdk){if(sdk==HealthConnectClient.SDK_AVAILABLE)runCatching{HealthConnectClient.getOrCreate(c.activity)}.getOrNull()else null}
    var state by remember{mutableStateOf("Not synced")}
    var steps by remember{mutableStateOf<Long?>(null)}
    var heart by remember{mutableStateOf<String?>(null)}
    var oxygen by remember{mutableStateOf<String?>(null)}
    var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val permissionLauncher=rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()){granted->state=if(granted.containsAll(permissions))"Permission granted. Tap Refresh."else"Some permissions not granted"}
    fun refresh(){
        val api=client?:return
        scope.launch{
            busy=true;state="Reading granted data…"
            try{
                val granted=api.permissionController.getGrantedPermissions()
                if(!granted.containsAll(permissions)){steps=null;heart=null;oxygen=null;state="Grant data permissions first";return@launch}
                val start=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant();val end=Instant.now()
                val range=TimeRangeFilter.between(start,end)
                steps=api.aggregate(AggregateRequest(metrics=setOf(StepsRecord.COUNT_TOTAL),timeRangeFilter=range))[StepsRecord.COUNT_TOTAL]
                val hr=api.readRecords(ReadRecordsRequest(HeartRateRecord::class,timeRangeFilter=range,ascendingOrder=false,pageSize=50)).records.flatMap{it.samples}.maxByOrNull{it.time}
                val ox=api.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class,timeRangeFilter=range,ascendingOrder=false,pageSize=50)).records.maxByOrNull{it.time}
                heart=hr?.let{"${it.beatsPerMinute} bpm · ${it.time.atZone(ZoneId.systemDefault()).toLocalTime().toString().take(5)}"}
                oxygen=ox?.let{"${it.percentage.value}% · ${it.time.atZone(ZoneId.systemDefault()).toLocalTime().toString().take(5)}"}
                state="Last refreshed just now"
            }catch(e:Exception){steps=null;heart=null;oxygen=null;state="Health Connect read unavailable"}
            finally{busy=false}
        }
    }
    LaunchedEffect(client){if(client!=null && runCatching{client.permissionController.getGrantedPermissions().containsAll(permissions)}.getOrDefault(false))refresh()}
    Surface(shape=RoundedCornerShape(21.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Health Connect",fontWeight=FontWeight.Bold,fontSize=18.sp)
            Text("Steps today: ${steps?.toString()?:"—"}",fontSize=26.sp,fontWeight=FontWeight.Bold)
            Text("Latest synced heart rate: ${heart?:"—"}",fontSize=13.sp)
            Text("Latest synced oxygen: ${oxygen?:"—"}",fontSize=13.sp)
            Text("Synced values may originate from your watch, phone or another authorized app and are not live BLE readings.",fontSize=12.sp)
            Text(state,fontSize=12.sp)
            if(client!=null){
                OutlinedButton(onClick={permissionLauncher.launch(permissions)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Grant read-only access")}
                Button(onClick={refresh()},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(busy)"Reading…"else"Refresh synced metrics")}
            }else Text("Health Connect unavailable. Install or enable it and authorize your wearable companion app.",fontSize=13.sp)
        }
    }
}
class RescueHealthPrivacyActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:android.os.Bundle?){super.onCreate(savedInstanceState);setContent{MaterialTheme{Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){Text("RescueLink health data",fontSize=25.sp,fontWeight=FontWeight.Bold);Text("Read-only access to steps, heart rate and oxygen saturation. These data appear on the Wearables screen and are not sent to SMS, AI, or the dashboard. RescueLink does not diagnose or automatically alert from measurements. Revoke access in Health Connect at any time.");Button(onClick={finish()}){Text("Close")}}}}}
}
