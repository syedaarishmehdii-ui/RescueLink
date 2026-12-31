package com.rescuelink.app

import android.content.Context
import android.location.Geocoder
import android.location.Address
import android.os.Build
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
            connection.connectTimeout=5500;connection.readTimeout=if(url.contains("photon.komoot.io"))7500 else 16000
            connection.setRequestProperty("User-Agent","RescueLink/3.3 Android (https://github.com/syedaarishmehdii-ui/RescueLink)")
            check(connection.responseCode==200){"Map service unavailable"}
            connection.inputStream.use{input->val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;check(out.size()+n<4_000_000);out.write(buf,0,n)};out.toString("UTF-8")}
        }finally{connection.disconnect()}
    }
}
// Explicit submitted searches only. Photon demo permits very occasional project use.
// Device Geocoder is a secondary best-effort fallback; neither is safety-critical.
@Suppress("DEPRECATION")
internal suspend fun onlinePlaceSearch(context:Context,query:String,bias:Point?=null):List<RemotePlace>{
    val q=query.trim().take(120)
    if(q.length<2)return emptyList()
    val biasKey=bias?.let{String.format(Locale.US,"%.3f,%.3f",it.lat,it.lon)}.orEmpty()
    val k=q.lowercase(Locale.ROOT)+"|"+biasKey
    synchronized(geocodeCache){geocodeCache[k]}?.let{return it}
    val biasParam=bias?.let{String.format(Locale.US,"&lat=%.5f&lon=%.5f",it.lat,it.lon)}.orEmpty()
    val url="https://photon.komoot.io/api/?limit=8&q="+URLEncoder.encode(q,"UTF-8")+biasParam
    val primary=try{
        val a=JSONObject(requestText(url)).getJSONArray("features")
        List(a.length()){i->
            val row=a.getJSONObject(i);val p=row.getJSONObject("properties")
            val xy=row.getJSONObject("geometry").getJSONArray("coordinates")
            val street=listOf(p.optString("housenumber"),p.optString("street")).filter{it.isNotBlank()}.joinToString(" ")
            val label=p.optString("name").ifBlank{street.ifBlank{p.optString("city").ifBlank{q}}}
            val detail=listOf(street,p.optString("district"),p.optString("city"),p.optString("state"),p.optString("country")).filter{it.isNotBlank()&&it!=label}.distinct().joinToString(", ")
            RemotePlace(label,detail,Point(xy.getDouble(1),xy.getDouble(0)))
        }
    }catch(e:CancellationException){throw e}catch(e:Exception){emptyList()}
    val result=if(primary.isNotEmpty())primary else {
        val addresses=if(!Geocoder.isPresent())emptyList<Address>()else withTimeoutOrNull(8000){
            if(Build.VERSION.SDK_INT>=33)suspendCancellableCoroutine<List<Address>>{cont->
                runCatching{Geocoder(context,Locale.getDefault()).getFromLocationName(q,5,object:Geocoder.GeocodeListener{
                    override fun onGeocode(addresses:MutableList<Address>){if(cont.isActive)cont.resume(addresses.toList())}
                    override fun onError(errorMessage:String?){if(cont.isActive)cont.resume(emptyList())}
                })}.onFailure{if(cont.isActive)cont.resume(emptyList())}
            }else withContext(Dispatchers.IO){Geocoder(context,Locale.getDefault()).getFromLocationName(q,5).orEmpty()}
        }.orEmpty()
        addresses.filter{it.hasLatitude()&&it.hasLongitude()}.map{a->
            val detail=(0..a.maxAddressLineIndex).mapNotNull{a.getAddressLine(it)}.joinToString(", ")
            RemotePlace(a.featureName?.takeIf{it.isNotBlank()}?:a.locality?:q,detail,Point(a.latitude,a.longitude))
        }
    }
    val valid=result.filter{it.point.lat.isFinite()&&it.point.lon.isFinite()&&it.point.lat in -90.0..90.0&&it.point.lon in -180.0..180.0}
    if(valid.isNotEmpty())synchronized(geocodeCache){geocodeCache[k]=valid}
    return valid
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
