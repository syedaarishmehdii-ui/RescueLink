package com.rescuelink.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.sqrt

data class Trusted(val name: String, val phone: String)
data class Incident(val id: String, val time: Long, val kind: String, val ended: Long = 0)
data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val time: Long)
data class Medical(val name: String = "", val blood: String = "", val allergies: String = "", val notes: String = "")

class RescueController(val activity: Activity) : LocationListener, SensorEventListener {
    private val prefs = activity.getSharedPreferences("rescue_v2", Context.MODE_PRIVATE)
    private val manager = activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val sensors = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tone: ToneGenerator? = null
    private var toneJob: Job? = null
    private var tickJob: Job? = null
    private var lastShake = 0L
    private var firstShake = 0L
    private var torchId: String? = null
    private var foreground = false
    private var syncBusy = false
    private var lastSync = 0L
    private var lastSyncedKey = ""
    private var dashboardVersion = 0
    private var secureRecordCount=0
    private var secureRecordWasSet=false
    fun enterSecureRecord(){
        val flag=android.view.WindowManager.LayoutParams.FLAG_SECURE
        if(secureRecordCount==0)secureRecordWasSet=(activity.window.attributes.flags and flag)!=0
        secureRecordCount++
        activity.window.addFlags(flag)
    }
    fun leaveSecureRecord(){
        secureRecordCount=(secureRecordCount-1).coerceAtLeast(0)
        if(secureRecordCount==0&&!secureRecordWasSet)activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }
    var profileRevision by mutableIntStateOf(0)
        private set
    fun refreshProfile(){profileRevision++}
    var dark by mutableStateOf(prefs.getBoolean("dark", true))
        private set
    var contacts by mutableStateOf(readContacts())
        private set
    var incidents by mutableStateOf(readIncidents())
        private set
    var medical by mutableStateOf(readMedical())
        private set
    var fix by mutableStateOf(readFix())
        private set
    var gpsStatus by mutableStateOf("Location not requested")
        private set
    var online by mutableStateOf(false)
        private set
    var battery by mutableIntStateOf(-1)
        private set
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    var shakeArmed by mutableStateOf(prefs.getBoolean("shakeArmed",false))
        private set
    var autoSms by mutableStateOf(prefs.getBoolean("autoSmsArmed",false) && hasSmsPermission())
        private set
    var smsStatus by mutableStateOf(if(autoSms) "Automatic SMS armed" else "Automatic SMS off")
        private set
    var siren by mutableStateOf(false)
        private set
    var torch by mutableStateOf(false)
        private set
    var timerEnd by mutableLongStateOf(0L)
        private set
    var timerNotice by mutableStateOf(false)
        private set
    var demoEnabled by mutableStateOf(false)
        private set
    var dashboardUsb by mutableStateOf(prefs.getBoolean("dashboardUsb",false))
        private set
    var demoToken by mutableStateOf(prefs.getString("demoToken", "") ?: "")
        private set
    var syncState by mutableStateOf("Dashboard disabled")
        private set
    var compass by mutableFloatStateOf(0f)
        private set
    var compassAvailable by mutableStateOf(false)
        private set
    val active: Incident? get() = incidents.firstOrNull { it.ended == 0L }
    val maps = OfflineStore(activity)
    val wearable = WearableMonitor(activity.applicationContext)
    private fun jsonArray(key: String) = runCatching { JSONArray(prefs.getString(key, "[]") ?: "[]") }.getOrDefault(JSONArray())
    private fun readContacts() = runCatching { val a=jsonArray("contacts"); List(a.length()) { i -> a.getJSONObject(i).let { Trusted(it.getString("name"),it.getString("phone")) } } }.getOrDefault(emptyList())
    private fun readIncidents() = runCatching { val a=jsonArray("incidents"); List(a.length()) { i -> a.getJSONObject(i).let { Incident(it.getString("id"), it.getLong("time"),it.getString("kind"),it.optLong("ended")) } } }.getOrDefault(emptyList())
    private fun readMedical() = runCatching { JSONObject(prefs.getString("medical","{}") ?: "{}").let { Medical(it.optString("name"),it.optString("blood"),it.optString("allergies"),it.optString("notes")) } }.getOrDefault(Medical())
    private fun readFix() = runCatching { JSONObject(prefs.getString("fix","{}") ?: "{}").let { Fix(it.getDouble("lat"), it.getDouble("lon"), it.getDouble("accuracy").toFloat(),it.getLong("time")) } }.getOrNull()
    fun toggleTheme() { dark = !dark; prefs.edit().putBoolean("dark", dark).apply() }
    fun saveMedical(value: Medical) { medical=value; prefs.edit().putString("medical",JSONObject().put("name",value.name).put("blood",value.blood).put("allergies",value.allergies).put("notes",value.notes).toString()).apply() }
    fun addContact(name: String, phone: String): Boolean {
        val clean=phone.trim()
        if(name.isBlank() || !Regex("^\\+?[0-9][0-9 ()-]{5,19}$").matches(clean) || clean.count { it.isDigit() } !in 7..15 || contacts.size>=20) return false
        if(contacts.any{it.phone.replace(Regex("[^0-9+]"),"")==clean.replace(Regex("[^0-9+]"),"")})return false
        contacts=contacts+Trusted(name.trim().take(60),clean); saveContacts(); return true
    }
    fun removeContact(index: Int) { contacts=contacts.filterIndexed { i,_ -> i!=index }; saveContacts(); if(contacts.isEmpty())updateAutoSms(false) }
    private fun saveContacts() { val a=JSONArray(); contacts.forEach { a.put(JSONObject().put("name",it.name).put("phone",it.phone)) }; prefs.edit().putString("contacts",a.toString()).apply() }
    private fun saveIncidents() { val a=JSONArray(); incidents.forEach { a.put(JSONObject().put("id",it.id).put("time",it.time).put("kind",it.kind).put("ended",it.ended)) }; prefs.edit().putString("incidents",a.toString()).apply() }
    fun startSOS(kind: String = "Manual SOS") {
        if(active!=null) return
        incidents=(listOf(Incident(UUID.randomUUID().toString(),System.currentTimeMillis(),kind))+incidents).take(100)
        saveIncidents(); cancelTimer()
        if(autoSms) sendEmergencySms() else smsStatus="Automatic SMS off; use contact message buttons"
        sync(force=true)
    }
    fun safe() { val id=active?.id ?: return; incidents=incidents.map { if(it.id==id) it.copy(ended=System.currentTimeMillis()) else it }; saveIncidents(); stopSiren(); sync(force=true) }
    fun clearResolved() { incidents=incidents.filter { it.ended==0L }; saveIncidents() }
    fun hasLocation() = ContextCompat.checkSelfPermission(activity,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(activity,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
    fun startLocation() {
        if(!foreground) return
        if(!hasLocation()) { gpsStatus="Permission required"; return }
        runCatching {
            manager.removeUpdates(this)
            val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER).filter { manager.isProviderEnabled(it) }
            if(providers.isEmpty()) { gpsStatus="Location disabled"; return }
            gpsStatus="Acquiring location"
            providers.forEach { p ->
                runCatching { manager.getLastKnownLocation(p)?.let { onLocationChanged(it) } }
                runCatching { manager.requestLocationUpdates(p,3000L,3f,this,activity.mainLooper) }
            }
        }.onFailure { gpsStatus="Location unavailable" }
    }
    override fun onLocationChanged(location: Location) {
        val old=fix
        if(old!=null && location.time < old.time) return
        val f=Fix(location.latitude,location.longitude,location.accuracy,location.time)
        fix=f; gpsStatus="Location available"
        prefs.edit().putString("fix",JSONObject().put("lat",f.lat).put("lon",f.lon).put("accuracy",f.accuracy.toDouble()).put("time",f.time).toString()).apply()
    }
    override fun onProviderEnabled(provider: String) { startLocation() }
    override fun onProviderDisabled(provider: String) { gpsStatus="Check location settings" }
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
    fun startForeground() {
        foreground=true
        startLocation()
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_UI) }
        compassAvailable=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_UI) } ?: false
        tickJob?.cancel()
        tickJob=scope.launch { while(isActive) {
            now=System.currentTimeMillis()
            RescueTrackingService.latest?.let{if(fix==null||it.time>fix!!.time){fix=it;gpsStatus="Location available"}}
            val cm=activity.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            online=cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true
            battery=activity.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: -1
            if(timerEnd>0 && now>=timerEnd) { cancelTimer(); timerNotice=true }
            sync(); delay(1000)
        } }
    }
    fun stopForeground() {
        foreground=false; tickJob?.cancel(); runCatching { manager.removeUpdates(this) }; sensors.unregisterListener(this)
        wearable.stopScan(); if(wearable.connected || wearable.connecting) wearable.disconnect()
        stopSiren(); if(torch) toggleTorch()
    }
    fun close() { stopForeground(); wearable.close(); scope.cancel() }
    fun armShake(value: Boolean) { shakeArmed=value; prefs.edit().putBoolean("shakeArmed",value).apply(); firstShake=0L; lastShake=0L }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onSensorChanged(event: SensorEvent) {
        if(event.sensor.type==Sensor.TYPE_ROTATION_VECTOR) {
            val r=FloatArray(9); val a=FloatArray(3)
            SensorManager.getRotationMatrixFromVector(r,event.values); SensorManager.getOrientation(r,a)
            compass=((Math.toDegrees(a[0].toDouble())+360)%360).toFloat()
        } else if(event.sensor.type==Sensor.TYPE_ACCELEROMETER && shakeArmed && active==null) {
            val strength=sqrt(event.values.take(3).sumOf { (it*it).toDouble() })/SensorManager.GRAVITY_EARTH
            val t=SystemClock.elapsedRealtime()
            if(strength>2.8 && t-lastShake>500) {
                lastShake=t
                if(firstShake!=0L && t-firstShake<2200) { firstShake=0; armShake(false); startSOS("Shake SOS") }
                else firstShake=t
            }
        }
    }
    fun startTimer(minutes: Int) { timerNotice=false; timerEnd=System.currentTimeMillis()+minutes.coerceIn(1,120)*60000L; prefs.edit().putLong("timer",timerEnd).apply() }
    fun cancelTimer() { timerEnd=0; prefs.edit().remove("timer").apply() }
    fun dismissTimer() { timerNotice=false }
    fun toggleSiren() {
        if(siren) { stopSiren(); return }
        runCatching {
            tone=ToneGenerator(AudioManager.STREAM_ALARM,75); siren=true
            toneJob=scope.launch { while(isActive) { tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,650); delay(1000) } }
        }.onFailure { toast("Siren unavailable") }
    }
    private fun stopSiren() { toneJob?.cancel(); runCatching { tone?.stopTone(); tone?.release() }; tone=null; siren=false }
    fun toggleTorch() {
        if(!torch && ContextCompat.checkSelfPermission(activity,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) { activity.requestPermissions(arrayOf(Manifest.permission.CAMERA),244); return }
        runCatching {
            val cam=activity.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id=torchId ?: cam.cameraIdList.firstOrNull { cam.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)==true } ?: error("No flashlight")
            cam.setTorchMode(id,!torch); torchId=id; torch=!torch
        }.onFailure { toast("Flashlight unavailable") }
    }
    fun dial(phone: String="112") = open(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",phone.replace(Regex("[^0-9+]"),""),null)))
    fun hasSmsPermission() = ContextCompat.checkSelfPermission(activity,Manifest.permission.SEND_SMS)==PackageManager.PERMISSION_GRANTED
    fun updateAutoSms(value:Boolean) {
        autoSms=value && hasSmsPermission() && contacts.isNotEmpty()
        prefs.edit().putBoolean("autoSmsArmed",autoSms).apply()
        smsStatus=if(autoSms) "Automatic SMS armed" else "Automatic SMS off"
    }
    private fun emergencyMessage():String {
        val f=listOfNotNull(fix,RescueTrackingService.latest).maxByOrNull{it.time}
        val pos=if(f==null) "Location unavailable." else "Last GPS: https://maps.google.com/?q=${"%.5f".format(java.util.Locale.US,f.lat)},${"%.5f".format(java.util.Locale.US,f.lon)} (${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.US).format(java.util.Date(f.time))}, ±${f.accuracy.toInt()}m)"
        return "SOS! I need urgent help. Please call me now. $pos"
    }
    fun message(contact: Trusted) {
        this.open(Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",contact.phone.replace(Regex("[^0-9+]"),""),null)).putExtra("sms_body",emergencyMessage()))
    }
    @Suppress("DEPRECATION")
    fun sendEmergencySms() {
        if(!hasSmsPermission()) { smsStatus="SMS permission unavailable; use the message button"; return }
        if(contacts.isEmpty()) { smsStatus="No emergency contacts saved"; return }
        val sms=runCatching { android.telephony.SmsManager.getDefault() }.getOrNull() ?: run { smsStatus="SMS unavailable on this device"; return }
        val message=emergencyMessage()
        var submitted=0
        contacts.forEach { contact -> runCatching {
            val number=contact.phone.replace(Regex("[^0-9+]"),"")
            val parts=sms.divideMessage(message)
            if(parts.size==1) sms.sendTextMessage(number,null,parts[0],null,null)
            else sms.sendMultipartTextMessage(number,null,parts,null,null)
            submitted++
        } }
        smsStatus="Submitted $submitted of ${contacts.size} to Android SMS; delivery not verified."
    }
    fun open(intent: Intent) { runCatching { activity.startActivity(intent) }.onFailure { toast("No compatible application installed") } }
    fun toast(s:String) { Toast.makeText(activity,s,Toast.LENGTH_SHORT).show() }
    fun configureDashboard(token:String, enabled:Boolean,usb:Boolean=dashboardUsb) {
        dashboardVersion++
        demoToken=token.trim(); demoEnabled=enabled && demoToken.isNotBlank();dashboardUsb=usb
        prefs.edit().putString("demoToken",demoToken).putBoolean("dashboardUsb",usb).apply()
        lastSyncedKey=""; lastSync=0
        syncState=if(demoEnabled) "Ready for next alert" else "Dashboard disabled"
    }
    private fun sync(force:Boolean=false) {
        if(!foreground || !demoEnabled || syncBusy) return
        val item=incidents.firstOrNull() ?: return
        val key="${item.id}:${item.ended}"
        if(!force && (SystemClock.elapsedRealtime()-lastSync<10000 || (item.ended!=0L && key==lastSyncedKey))) return
        val f=fix; val token=demoToken; val version=dashboardVersion;val host=if(dashboardUsb)"127.0.0.1"else"10.0.2.2"
        val data=JSONObject().put("id",item.id).put("kind",item.kind).put("created",item.time).put("ended",item.ended)
            .put("battery",battery).put("lat",f?.lat ?: JSONObject.NULL).put("lon",f?.lon ?: JSONObject.NULL)
            .put("accuracy",f?.accuracy?.toDouble() ?: JSONObject.NULL).put("fixTime",f?.time ?: JSONObject.NULL)
        syncBusy=true; lastSync=SystemClock.elapsedRealtime(); syncState="Connecting to dashboard"
        scope.launch {
            val result=withContext(Dispatchers.IO) {
                runCatching {
                    val c=URL("http://$host:8765/api/incident").openConnection() as HttpURLConnection
                    try {
                        c.connectTimeout=3500; c.readTimeout=3500; c.requestMethod="POST"; c.doOutput=true
                        c.setRequestProperty("Authorization","Bearer $token"); c.setRequestProperty("Content-Type","application/json")
                        c.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
                        check(c.responseCode in 200..299) { "HTTP ${c.responseCode}" }
                    } finally { c.disconnect() }
                }
            }
            if(version==dashboardVersion && demoEnabled) {
                syncState=if(result.isSuccess) "Dashboard received latest update" else "Dashboard unreachable; retry pending"
                if(result.isSuccess) lastSyncedKey=key
            }
            syncBusy=false
        }
    }
}
