package com.rescuelink.app

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.UUID
import kotlin.math.pow

private fun standardUuid(id:String)=UUID.fromString("0000$id-0000-1000-8000-00805f9b34fb")
private val HEART=standardUuid("2a37")
private val SPOT=standardUuid("2a5e")
private val CONTINUOUS=standardUuid("2a5f")
private val CCCD=standardUuid("2902")
data class WearableDevice(val device:BluetoothDevice,val label:String,val address:String,val rssi:Int)
internal data class TimedVital(val value:Double,val time:Long,val source:String)
internal fun decodeHeart(data:ByteArray):Int? {
    if(data.size<2)return null
    val sixteen=(data[0].toInt() and 1)!=0
    if(sixteen&&data.size<3)return null
    val value=(data[1].toInt() and 255)+(if(sixteen)(data[2].toInt() and 255)*256 else 0)
    return value.takeIf{it in 1..300}
}
internal fun sfloat(data:ByteArray,index:Int):Double? {
    if(index<0||index+1>=data.size)return null
    val raw=(data[index].toInt() and 255) or ((data[index+1].toInt() and 255) shl 8)
    if(raw in setOf(0x07FE,0x07FF,0x0800,0x0801,0x0802))return null
    var mantissa=raw and 0xfff; if(mantissa>=0x800)mantissa-=0x1000
    var exponent=raw ushr 12;if(exponent>=8)exponent-=16
    return (mantissa*10.0.pow(exponent)).takeIf{it.isFinite()}
}
internal fun plxValid(data:ByteArray,spot:Boolean):Boolean {
    if(data.size<5)return false
    val flags=data[0].toInt() and 255
    // Don't display measurements carrying optional status fields: validity flags are vendor-dependent.
    return if(spot)(flags and 0x06)==0 else (flags and 0x0c)==0
}
@Suppress("MissingPermission","DEPRECATION")
class WearableMonitor(private val context:Context) {
    private val handler=Handler(Looper.getMainLooper())
    private val bluetooth=context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter get()=bluetooth?.adapter
    private var gatt:BluetoothGatt?=null
    private val pending=ArrayDeque<BluetoothGattCharacteristic>()
    private var subscribed=0
    var devices by mutableStateOf<List<WearableDevice>>(emptyList())
        private set
    var scanning by mutableStateOf(false)
        private set
    var connected by mutableStateOf(false)
        private set
    var state by mutableStateOf("Not connected")
        private set
    internal var heart by mutableStateOf<TimedVital?>(null)
        private set
    internal var oxygen by mutableStateOf<TimedVital?>(null)
        private set
    fun permissions()=if(Build.VERSION.SDK_INT>=31)arrayOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT)else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    fun hasPermissions()=permissions().all{ContextCompat.checkSelfPermission(context,it)==PackageManager.PERMISSION_GRANTED}
    private val scanCallback=object:ScanCallback(){
        override fun onScanResult(callbackType:Int,result:ScanResult){
            handler.post {
                if(!scanning)return@post
                runCatching{
                    val dev=result.device;val name=dev.name ?: result.scanRecord?.deviceName ?: "Unnamed BLE device"
                    val entry=WearableDevice(dev,name,dev.address,result.rssi)
                    devices=(devices.filterNot{it.address==entry.address}+entry).sortedByDescending{it.rssi}.take(50)
                }
            }
        }
        override fun onScanFailed(errorCode:Int){handler.post{scanning=false;state="Scan failed ($errorCode)"}}
    }
    private val stopAfter=Runnable{stopScan()}
    fun scan(){
        if(!hasPermissions()){state="Bluetooth permission required";return}
        stopScan()
        val scanner=runCatching{adapter?.bluetoothLeScanner}.getOrNull()
        if(scanner==null){state="Bluetooth LE unavailable or Bluetooth off";return}
        devices=emptyList();scanning=true;state="Searching nearby Bluetooth LE devices"
        runCatching{scanner.startScan(scanCallback);handler.postDelayed(stopAfter,12000)}.onFailure{scanning=false;state="Could not start scan"}
    }
    fun stopScan(){
        handler.removeCallbacks(stopAfter)
        if(scanning)runCatching{adapter?.bluetoothLeScanner?.stopScan(scanCallback)}
        scanning=false
        if(!connected&&state.startsWith("Searching"))state="Scan ended · select a device"
    }
    fun connect(device:WearableDevice){
        if(!hasPermissions()){state="Bluetooth permission required";return}
        stopScan();disconnect();heart=null;oxygen=null;state="Connecting to ${device.label}"
        runCatching{gatt=device.device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE)}.onFailure{state="Connection failed"}
    }
    fun disconnect(){
        val old=gatt;gatt=null;runCatching{old?.disconnect();old?.close()};connected=false;pending.clear();state="Disconnected";heart=null;oxygen=null
    }
    fun close(){stopScan();disconnect();handler.removeCallbacksAndMessages(null)}
    private fun next(g:BluetoothGatt){
        if(gatt!==g)return
        while(pending.isNotEmpty()){
            val ch=pending.removeFirst()
            val descriptor=ch.getDescriptor(CCCD)?:continue
            val indicate=(ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE)!=0 && (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY)==0
            val bytes=if(indicate)BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            val ok=runCatching{
                if(!g.setCharacteristicNotification(ch,true))false
                else if(Build.VERSION.SDK_INT>=33)g.writeDescriptor(descriptor,bytes)==android.bluetooth.BluetoothStatusCodes.SUCCESS
                else{descriptor.value=bytes;g.writeDescriptor(descriptor)}
            }.getOrDefault(false)
            if(ok){state="Subscribing to supported measurements";return}
        }
        state=if(subscribed>0)"Connected · waiting for sensor readings" else "Connected · no supported live measurement service"
    }
    private fun receive(g:BluetoothGatt,uuid:UUID,bytes:ByteArray){
        handler.post{
            if(gatt!==g)return@post
            val t=System.currentTimeMillis()
            when(uuid){
                HEART->decodeHeart(bytes)?.let{heart=TimedVital(it.toDouble(),t,"BLE heart rate")}
                SPOT,CONTINUOUS->if(plxValid(bytes,uuid==SPOT)){
                    sfloat(bytes,1)?.takeIf{it in 0.0..100.0}?.let{oxygen=TimedVital(it,t,"BLE pulse oximeter")}
                    sfloat(bytes,3)?.takeIf{it in 1.0..300.0}?.let{heart=TimedVital(it,t,"BLE pulse oximeter")}
                }
            }
        }
    }
    private val callback=object:BluetoothGattCallback(){
        override fun onConnectionStateChange(g:BluetoothGatt,status:Int,newState:Int){handler.post{
            if(gatt!==g){runCatching{g.close()};return@post}
            if(status==BluetoothGatt.GATT_SUCCESS&&newState==BluetoothProfile.STATE_CONNECTED){
                connected=true;state="Discovering services";if(!runCatching{g.discoverServices()}.getOrDefault(false))state="Service discovery failed"
            }else if(newState==BluetoothProfile.STATE_DISCONNECTED||status!=BluetoothGatt.GATT_SUCCESS){
                disconnect();state="Device disconnected ($status)"
            }
        }}
        override fun onServicesDiscovered(g:BluetoothGatt,status:Int){handler.post{
            if(gatt!==g)return@post
            if(status!=BluetoothGatt.GATT_SUCCESS){state="Service discovery failed";return@post}
            pending.clear();subscribed=0
            g.services.flatMap{it.characteristics}.filter{it.uuid in setOf(HEART,SPOT,CONTINUOUS)}.forEach{pending.add(it)}
            next(g)
        }}
        override fun onDescriptorWrite(g:BluetoothGatt,descriptor:BluetoothGattDescriptor,status:Int){handler.post{if(gatt===g){if(status==BluetoothGatt.GATT_SUCCESS)subscribed++;next(g)}}}
        override fun onCharacteristicChanged(g:BluetoothGatt,characteristic:BluetoothGattCharacteristic){if(Build.VERSION.SDK_INT<33)characteristic.value?.let{receive(g,characteristic.uuid,it.copyOf())}}
        override fun onCharacteristicChanged(g:BluetoothGatt,characteristic:BluetoothGattCharacteristic,value:ByteArray){receive(g,characteristic.uuid,value.copyOf())}
    }
}

@Composable fun ActivityHealthPanel(c:RescueController,aid:()->Unit) {
    val monitor=remember{WearableMonitor(c.activity)}
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){if(monitor.hasPermissions())monitor.scan()else c.toast("Bluetooth permission denied")}
    DisposableEffect(monitor){onDispose{monitor.close()}}
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Text("Health dashboard",fontWeight=FontWeight.Bold,fontSize=23.sp)
        Text("Live wearable measurements",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){
            VitalTile("Heart rate",monitor.heart,"bpm",c.now,Modifier.weight(1f))
            VitalTile("SpO₂",monitor.oxygen,"%",c.now,Modifier.weight(1f))
        }
        Surface(shape=RoundedCornerShape(21.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
            Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Text("Bluetooth LE",fontWeight=FontWeight.Bold,fontSize=18.sp);Text(monitor.state)
                Text("Supports devices exposing standard Heart Rate or Pulse Oximeter GATT services. Many watches use proprietary interfaces instead.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick={if(monitor.scanning)monitor.stopScan()else if(monitor.hasPermissions())monitor.scan()else launcher.launch(monitor.permissions())},modifier=Modifier.fillMaxWidth()){Text(if(monitor.scanning)"Stop scan" else "Scan nearby devices")}
                if(monitor.connected)OutlinedButton(onClick=monitor::disconnect,modifier=Modifier.fillMaxWidth()){Text("Disconnect")}
                monitor.devices.forEach{d->OutlinedButton(onClick={monitor.connect(d)},modifier=Modifier.fillMaxWidth()){Column(Modifier.weight(1f)){Text(d.label,fontWeight=FontWeight.SemiBold);Text("${d.address} · ${d.rssi} dBm",fontSize=11.sp)};Text("Connect")}}
            }
        }
        SyncedHealthPanel(c)
        Text("Readings are informational, not a diagnosis or continuous clinical monitor. No automatic SOS is triggered by an unverified wearable measurement. Bluetooth is disconnected when you leave Activity.",fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick=aid,modifier=Modifier.fillMaxWidth()){Text("Ask RescueAI / first-aid guide")}
    }
}
@Composable private fun VitalTile(label:String,v:TimedVital?,units:String,now:Long,modifier:Modifier=Modifier){
    Surface(modifier=modifier,shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(label,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
            Text(if(v==null)"—"else "${v.value.toInt()}",fontSize=35.sp,fontWeight=FontWeight.Bold)
            Text(units,fontSize=12.sp)
            Text(if(v==null)"Waiting for data"else if(now-v.time>30000)"Last reading · stale"else "Recent · ${v.source}",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
