package com.rescuelink.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal data class RemotePlace(val name:String,val details:String,val point:Point)
private val webMutex=Mutex()
private var lastRequest=0L
private val geocodeCache=object:LinkedHashMap<String,List<RemotePlace>>(32,.75f,true){
    override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,List<RemotePlace>>?)=size>40
}
// Public services for this small, interactive, noncommercial project demo only.
private suspend fun requestText(url:String):String=withContext(Dispatchers.IO){
    webMutex.withLock{
        val remaining=1100-(android.os.SystemClock.elapsedRealtime()-lastRequest)
        if(remaining>0)delay(remaining)
        lastRequest=android.os.SystemClock.elapsedRealtime()
        val connection=URL(url).openConnection() as HttpURLConnection
        try{
            connection.connectTimeout=8000;connection.readTimeout=16000
            connection.setRequestProperty("User-Agent","RescueLink/3.2 Android (https://github.com/syedaarishmehdii-ui/RescueLink)")
            check(connection.responseCode==200){"Map service unavailable"}
            connection.inputStream.use{input->val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;check(out.size()+n<4_000_000);out.write(buf,0,n)};out.toString("UTF-8")}
        }finally{connection.disconnect()}
    }
}
internal suspend fun onlinePlaceSearch(query:String):List<RemotePlace>{
    val q=query.trim().take(120)
    if(q.length<2)return emptyList()
    val k=q.lowercase(Locale.ROOT)
    synchronized(geocodeCache){geocodeCache[k]}?.let{return it}
    val url="https://nominatim.openstreetmap.org/search?format=jsonv2&limit=8&q="+URLEncoder.encode(q,"UTF-8")
    val a=JSONArray(requestText(url))
    val data=List(a.length()){i->
        val row=a.getJSONObject(i);val label=row.optString("display_name").take(240)
        RemotePlace(row.optString("name").ifBlank{label.substringBefore(",")},label,Point(row.getString("lat").toDouble(),row.getString("lon").toDouble()))
    }.filter{it.point.lat.isFinite()&&it.point.lon.isFinite()&&it.point.lat in -90.0..90.0&&it.point.lon in -180.0..180.0}
    synchronized(geocodeCache){geocodeCache[k]=data}
    return data
}
internal suspend fun onlineWalkingRoute(origin:Point,dest:Point):LocalRoute? {
    val coord=String.format(Locale.US,"%.6f,%.6f;%.6f,%.6f",origin.lon,origin.lat,dest.lon,dest.lat)
    val url="https://routing.openstreetmap.de/routed-foot/route/v1/driving/$coord?overview=full&geometries=geojson&steps=false&generate_hints=false"
    val json=JSONObject(requestText(url))
    if(json.optString("code")!="Ok")return null
    val first=json.getJSONArray("routes").getJSONObject(0)
    val a=first.getJSONObject("geometry").getJSONArray("coordinates")
    if(a.length()<2||a.length()>100000)return null
    val p=List(a.length()){i->a.getJSONArray(i).let{Point(it.getDouble(1),it.getDouble(0))}}
    if(p.any{!it.lat.isFinite()||!it.lon.isFinite()||it.lat !in -90.0..90.0||it.lon !in -180.0..180.0})return null
    val distance=first.getDouble("distance")
    return if(distance.isFinite()&&distance>=0)LocalRoute(p,distance)else null
}
