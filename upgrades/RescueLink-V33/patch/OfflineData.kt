package com.rescuelink.app

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.*

data class Point(val lat: Double, val lon: Double)
data class Road(val type:String,val points:List<Point>,val name:String="",val nodes:List<Long> = emptyList(),val walkable:Boolean=false,val footDirection:Int=0)
data class Place(val name: String,val category: String,val point: Point)
data class Region(val id:String,val name:String,val center:Point,val radius:Int,val time:Long,val roads:List<Road>,val places:List<Place>,val bytes:Long)
val categories=linkedMapOf("hospital" to "Hospitals","police" to "Police","fuel" to "Fuel","cafe" to "Cafés","pharmacy" to "Pharmacies","fire_station" to "Fire stations","clinic" to "Clinics","drinking_water" to "Water","restaurant" to "Restaurants","atm" to "ATMs","charging_station" to "EV charging","toilets" to "Toilets")

fun meters(a:Point,b:Point):Double {
    val p1=Math.toRadians(a.lat); val p2=Math.toRadians(b.lat)
    val dp=p2-p1; val dl=Math.toRadians(b.lon-a.lon)
    val h=sin(dp/2).pow(2)+cos(p1)*cos(p2)*sin(dl/2).pow(2)
    return 6371000.0*2*asin(sqrt(h.coerceIn(0.0,1.0)))
}
fun bearing(a:Point,b:Point):Int {
    val p1=Math.toRadians(a.lat); val p2=Math.toRadians(b.lat); val dl=Math.toRadians(b.lon-a.lon)
    return ((Math.toDegrees(atan2(sin(dl)*cos(p2),cos(p1)*sin(p2)-sin(p1)*cos(p2)*cos(dl)))+360)%360).roundToInt()%360
}
fun distanceLabel(m:Double)=if(m<1000) "${m.roundToInt()} m" else String.format(Locale.US,"%.1f km",m/1000)

class OfflineStore(context:Context) {
    private val dir=File(context.filesDir,"offline_regions").apply { mkdirs() }
    var regions by mutableStateOf(load())
        private set
    var busy by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    private fun load():List<Region> = dir.listFiles { f -> f.extension=="json" }?.mapNotNull { f -> runCatching { parse(JSONObject(f.readText()),f.length()) }.getOrNull() }?.sortedByDescending { it.time } ?: emptyList()
    private fun parse(wrapper:JSONObject, bytes:Long):Region {
        val elements=wrapper.getJSONObject("osm").getJSONArray("elements")
        val roads=ArrayList<Road>(); val places=ArrayList<Place>()
        for(i in 0 until elements.length()) {
            val e=elements.getJSONObject(i); val tags=e.optJSONObject("tags") ?: continue
            val road=tags.optString("highway")
            val geometry=e.optJSONArray("geometry")
            if(road.isNotBlank() && geometry!=null && geometry.length()>1) {
                val pts=List(geometry.length()) { j -> geometry.getJSONObject(j).let { Point(it.getDouble("lat"),it.getDouble("lon")) } }
                val ids=e.optJSONArray("nodes")
                val nodeIds=if(ids!=null&&ids.length()==pts.size)List(ids.length()){ids.optLong(it)}else emptyList()
                val name=tags.optString("name").take(180)
                val foot=tags.optString("foot")
                val access=tags.optString("access")
                val permitted=(road in setOf("residential","living_street","service","unclassified","tertiary","secondary","primary","pedestrian","footway","path","steps","track") && access !in setOf("no","private") && foot !in setOf("no","private") && (road !in setOf("primary","secondary")||foot in setOf("yes","designated","permissive")||tags.optString("sidewalk") in setOf("both","left","right","yes"))) || (foot in setOf("yes","designated","permissive")&&road !in setOf("motorway","motorway_link","trunk","trunk_link","construction","proposed"))
                val direction=when(tags.optString("oneway:foot")){"yes","1","true"->1;"-1"->-1;else->0}
                roads.add(Road(road,pts,name,nodeIds,permitted,direction))
                if(name.isNotBlank())places.add(Place(name,"street",pts[pts.size/2]))
            }
            val category=tags.optString("amenity")
            if(category in categories) {
                val c=e.optJSONObject("center") ?: e
                if(c.has("lat") && c.has("lon")) {
                    val label=tags.optString("name").ifBlank { categories.getValue(category)+" (unnamed)" }
                    places.add(Place(label,category,Point(c.getDouble("lat"),c.getDouble("lon"))))
                }
            }
        }
        return Region(wrapper.getString("id"),wrapper.getString("name"),Point(wrapper.getDouble("lat"),wrapper.getDouble("lon")),wrapper.getInt("radius"),wrapper.getLong("time"),roads,places.distinctBy { Triple(it.name,it.point.lat,it.point.lon) },bytes)
    }
    suspend fun download(name:String, center:Point, radius:Int):Region? {
        if(busy) return null
        if(name.isBlank() || !center.lat.isFinite() || !center.lon.isFinite() || center.lat !in -80.0..80.0 || center.lon !in -179.0..179.0 || radius !in 500..1500) { status="Use a name, valid coordinates and a radius of 500–1500 m."; return null }
        if(regions.size>=8) { status="Delete an old region first (maximum 8)."; return null }
        busy=true; status="Downloading roads and places…"
        return try {
            val region=withContext(Dispatchers.IO) {
                val rad=radius.toDouble()/111195.0
                val lonRad=rad/cos(Math.toRadians(center.lat))
                val bbox=String.format(Locale.US,"%.6f,%.6f,%.6f,%.6f",center.lat-rad,center.lon-lonRad,center.lat+rad,center.lon+lonRad)
                val filter=categories.keys.joinToString("|")
                val query="""[out:json][timeout:35];way["highway"]($bbox);out geom; nwr["amenity"~"^($filter)$"]($bbox);out center;"""
                val c=URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection
                val raw=try {
                    c.connectTimeout=15000; c.readTimeout=60000; c.requestMethod="POST"; c.doOutput=true
                    c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8")
                    c.setRequestProperty("User-Agent","RescueLink-CollegeDemo/2.0")
                    c.outputStream.use { it.write(("data="+URLEncoder.encode(query,"UTF-8")).toByteArray()) }
                    check(c.responseCode==200) { "Map server returned HTTP ${c.responseCode}. Try again later." }
                    c.inputStream.buffered().use { input ->
                        val out=java.io.ByteArrayOutputStream(); val buffer=ByteArray(16384)
                        while(true) { val n=input.read(buffer); if(n<0) break; check(out.size()+n<=15*1024*1024) { "Region too large; choose a smaller area." }; out.write(buffer,0,n) }
                        JSONObject(out.toString("UTF-8"))
                    }
                } finally { c.disconnect() }
                check(!raw.has("remark")) { "Map server returned incomplete data. Try later or choose a smaller radius." }
                val id=java.util.UUID.randomUUID().toString()
                val wrapper=JSONObject().put("id",id).put("name",name.trim().take(80)).put("lat",center.lat).put("lon",center.lon).put("radius",radius).put("time",System.currentTimeMillis()).put("osm",raw)
                val serialized=wrapper.toString()
                val parsed=parse(wrapper,serialized.toByteArray().size.toLong())
                check(parsed.roads.isNotEmpty() || parsed.places.isNotEmpty()) { "No roads or places returned for this area." }
                val temp=File(dir,"$id.tmp"); temp.writeText(serialized); check(temp.renameTo(File(dir,"$id.json"))) { "Couldn't save region." }
                parsed
            }
            regions=listOf(region)+regions; status="Saved: ${region.roads.size} roads · ${region.places.size} places"; region
        } catch(e:Exception) { if(e is kotlinx.coroutines.CancellationException) throw e; status=e.message?.take(200) ?: "Download failed. Check connection."; null }
        finally { busy=false }
    }
    fun delete(region:Region) { if(File(dir,"${region.id}.json").delete()) regions=regions.filterNot { it.id==region.id } else status="Could not delete region." }
}
