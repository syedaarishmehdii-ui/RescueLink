package com.rescuelink.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

class RescueTrackingService:Service(),LocationListener {
    companion object {
        private const val CHANNEL="rescuelink_gps_v3"
        private const val ID=18023
        private const val STOP="com.rescuelink.app.STOP_TRACKING"
        var running by mutableStateOf(false)
        private set
        var latest by mutableStateOf<Fix?>(null)
        private set
        var status by mutableStateOf("Tracking is off")
        private set
        var trail by mutableStateOf<List<Fix>>(emptyList())
        private set
        private fun prefs(c:Context)=c.getSharedPreferences("rescue_tracking_v3",Context.MODE_PRIVATE)
        fun loadTrail(c:Context){
            if(running)return
            trail=runCatching{val a=JSONArray(prefs(c).getString("trail","[]")?:"[]");List(a.length()){i->a.getJSONObject(i).let{Fix(it.getDouble("lat"),it.getDouble("lon"),it.getDouble("accuracy").toFloat(),it.getLong("time"))}}}.getOrDefault(emptyList())
            latest=null
        }
        fun clear(c:Context){if(!running){trail=emptyList();latest=null;prefs(c).edit().remove("trail").apply()}}
        fun start(c:Context) {
            runCatching{ContextCompat.startForegroundService(c,Intent(c,RescueTrackingService::class.java))}.onFailure{status="Couldn't start location service";Toast.makeText(c,"Couldn't start GPS tracking",Toast.LENGTH_SHORT).show()}
        }
        fun stop(c:Context){c.stopService(Intent(c,RescueTrackingService::class.java))}
        private fun save(c:Context){
            val a=JSONArray();trail.forEach{a.put(JSONObject().put("lat",it.lat).put("lon",it.lon).put("accuracy",it.accuracy.toDouble()).put("time",it.time))}
            prefs(c).edit().putString("trail",a.toString()).apply()
        }
    }
    private lateinit var manager:LocationManager
    override fun onCreate(){super.onCreate();manager=getSystemService(Context.LOCATION_SERVICE) as LocationManager}
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action==STOP){stopSelf();return START_NOT_STICKY}
        if(running)return START_NOT_STICKY
        val fine=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if(!fine&&!coarse){status="Location permission required";stopSelf();return START_NOT_STICKY}
        try {
            val notificationManager=getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(NotificationChannel(CHANNEL,"RescueLink GPS tracking",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val stop=PendingIntent.getService(this,2,Intent(this,RescueTrackingService::class.java).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val note=Notification.Builder(this,CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("RescueLink live GPS")
                .setContentText("Private location trail is being recorded")
                .setContentIntent(open)
                .setOngoing(true)
                .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",stop).build()).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(ID,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)else startForeground(ID,note)
            loadTrail(this);trail=emptyList();latest=null;save(this)
            running=true;status="Acquiring GPS location…"
            val providers=listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER).filter{manager.isProviderEnabled(it)}
            if(providers.isEmpty())status="Enable device location"
            var registered=0
            providers.forEach{p->runCatching{manager.requestLocationUpdates(p,5000L,5f,this,Looper.getMainLooper());registered++}}
            if(registered==0){status="No location provider available; enable GPS and restart tracking";stopSelf()}
        }catch(e:Exception){status="Could not start GPS tracking";stopSelf()}
        return START_NOT_STICKY
    }
    override fun onLocationChanged(location:Location){
        if(!running)return
        val f=Fix(location.latitude,location.longitude,location.accuracy,location.time)
        val previous=latest
        if(previous!=null&&f.time<=previous.time)return
        latest=f;status="Recording location with visible notification"
        val last=trail.lastOrNull()
        if(last==null || f.time-last.time>=5000L && meters(Point(last.lat,last.lon),Point(f.lat,f.lon))>=3.0){
            trail=(trail+f).takeLast(400);save(this)
        }
        getSharedPreferences("rescue_v2",Context.MODE_PRIVATE).edit().putString("fix",JSONObject().put("lat",f.lat).put("lon",f.lon).put("accuracy",f.accuracy.toDouble()).put("time",f.time).toString()).apply()
    }
    override fun onProviderEnabled(provider:String){status="Location enabled"}
    override fun onProviderDisabled(provider:String){status="A location provider is disabled"}
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
    override fun onDestroy(){runCatching{manager.removeUpdates(this)};running=false;status="Tracking stopped";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()}
}
