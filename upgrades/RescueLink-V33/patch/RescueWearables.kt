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
import androidx.compose.ui.graphics.Color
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
    var connecting by mutableStateOf(false)
        private set
    var deviceName by mutableStateOf("")
        private set
    var deviceAddress by mutableStateOf("")
        private set
    var batteryPercent by mutableStateOf<Int?>(null)
        private set
    private val connectionTimeout=Runnable{if(connecting){disconnect();state="Connection timed out"}}
    private val BATTERY=standardUuid("2a19")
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
        stopScan();disconnect();heart=null;oxygen=null;deviceName=device.label;deviceAddress=device.address;connecting=true;state="Connecting to device…"
        runCatching{gatt=device.device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE);check(gatt!=null);handler.postDelayed(connectionTimeout,20000)}.onFailure{disconnect();state="Connection failed"}
    }
    fun disconnect(){
        handler.removeCallbacks(connectionTimeout);val old=gatt;gatt=null;runCatching{old?.disconnect();old?.close()};connected=false;connecting=false;deviceName="";deviceAddress="";batteryPercent=null;pending.clear();state="Disconnected";heart=null;oxygen=null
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
        state=if(subscribed>0)"Waiting for live sensor readings" else "No supported live measurement service"
        g.services.flatMap{it.characteristics}.firstOrNull{it.uuid==BATTERY && (it.properties and BluetoothGattCharacteristic.PROPERTY_READ)!=0}?.let{runCatching{g.readCharacteristic(it)}}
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
                handler.removeCallbacks(connectionTimeout);connecting=false;connected=true;state="Discovering services";if(!runCatching{g.discoverServices()}.getOrDefault(false))state="Service discovery failed"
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
        override fun onCharacteristicRead(g:BluetoothGatt,characteristic:BluetoothGattCharacteristic,status:Int){if(Build.VERSION.SDK_INT<33&&status==BluetoothGatt.GATT_SUCCESS&&characteristic.uuid==BATTERY){val b=characteristic.value?.firstOrNull()?.toInt()?.and(255);handler.post{if(gatt===g)batteryPercent=b?.takeIf{it in 0..100}}}}
        override fun onCharacteristicRead(g:BluetoothGatt,characteristic:BluetoothGattCharacteristic,value:ByteArray,status:Int){if(status==BluetoothGatt.GATT_SUCCESS&&characteristic.uuid==BATTERY){val b=value.firstOrNull()?.toInt()?.and(255);handler.post{if(gatt===g)batteryPercent=b?.takeIf{it in 0..100}}}}
        override fun onDescriptorWrite(g:BluetoothGatt,descriptor:BluetoothGattDescriptor,status:Int){handler.post{if(gatt===g){if(status==BluetoothGatt.GATT_SUCCESS)subscribed++;next(g)}}}
        override fun onCharacteristicChanged(g:BluetoothGatt,characteristic:BluetoothGattCharacteristic){if(Build.VERSION.SDK_INT<33)characteristic.value?.let{receive(g,characteristic.uuid,it.copyOf())}}
        override fun onCharacteristicChanged(g:BluetoothGatt,characteristic:BluetoothGattCharacteristic,value:ByteArray){receive(g,characteristic.uuid,value.copyOf())}
    }
}

@Composable internal fun WearableActivityPanel(c:RescueController){
    val monitor=c.wearable
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){if(monitor.hasPermissions())monitor.scan()else c.toast("Bluetooth permission denied")}
    val connectedColor=Color(0xFF26A66F)
    val idleColor=MaterialTheme.colorScheme.onSurfaceVariant
    Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Surface(shape=RoundedCornerShape(15.dp),color=MaterialTheme.colorScheme.surfaceVariant){Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Text("⌚",fontSize=24.sp)}}
                Column(Modifier.weight(1f)){
                    Text(if(monitor.connected||monitor.connecting)monitor.deviceName.ifBlank{"Bluetooth device"}else"Connect a device",fontSize=18.sp,fontWeight=FontWeight.Bold,maxLines=2)
                    Text(if(monitor.connected)"Connected"else if(monitor.connecting)"Connecting…"else"Not connected",fontSize=12.sp,color=if(monitor.connected)connectedColor else idleColor,fontWeight=FontWeight.SemiBold)
                    if(monitor.connected)Text(listOf(monitor.deviceAddress,monitor.batteryPercent?.let{"Battery $it%"}).filterNotNull().joinToString(" · "),fontSize=11.sp,color=idleColor)
                }
                if(monitor.connected)Text("●",color=connectedColor)
            }
            if(monitor.connected||monitor.connecting)Text(monitor.state,fontSize=12.sp,color=idleColor)
            if(monitor.connected||monitor.connecting)OutlinedButton(onClick=monitor::disconnect,modifier=Modifier.fillMaxWidth()){Text(if(monitor.connecting)"Cancel connection"else"Disconnect")}
            else {
                Button(onClick={if(monitor.scanning)monitor.stopScan()else if(monitor.hasPermissions())monitor.scan()else launcher.launch(monitor.permissions())},modifier=Modifier.fillMaxWidth()){Text(if(monitor.scanning)"Stop scanning"else"Find Bluetooth devices")}
                if(monitor.scanning)LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(monitor.state,fontSize=12.sp,color=idleColor)
                monitor.devices.take(15).forEach{d->
                    OutlinedButton(onClick={monitor.connect(d)},modifier=Modifier.fillMaxWidth()){
                        Column(Modifier.weight(1f)){Text(d.label,fontWeight=FontWeight.SemiBold,maxLines=1);Text(d.address,fontSize=10.sp)};Text("Connect")
                    }
                }
                Text("Use a compatible Bluetooth heart-rate or oxygen sensor. Many watches need their companion app.",fontSize=11.sp,color=idleColor)
            }
        }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){
        VitalTile("Heart rate",monitor.heart,"bpm",c.now,Modifier.weight(1f))
        VitalTile("SpO₂",monitor.oxygen,"%",c.now,Modifier.weight(1f))
    }
    SyncedHealthPanel(c)
    Text("Live readings require compatible sensors. Readings are informational; they do not trigger SOS. Your device stays connected while RescueLink is in the foreground.",fontSize=11.sp,color=idleColor)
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
