package com.rescuelink.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.http.HttpResponseCache
import android.os.SystemClock
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class CachedTile(val bitmap:Bitmap,val expires:Long)
private val tilesMemory=object:LruCache<TileKey,CachedTile>(22*1024*1024){
    override fun sizeOf(key:TileKey,value:CachedTile)=value.bitmap.allocationByteCount
}
private val requests=Semaphore(3)
private val cacheLock=Any()
internal fun cachedOnlineTiles(keys:List<TileKey>):List<MapRasterTile> = keys.mapNotNull{key->
    tilesMemory.get(key)?.takeIf{it.expires>SystemClock.elapsedRealtime()}?.let{MapRasterTile(key,it.bitmap)}
}
private suspend fun fetchTile(c:Context,key:TileKey):MapRasterTile?=requests.withPermit{
    cachedOnlineTiles(listOf(key)).firstOrNull()?.let{return@withPermit it}
    withContext(Dispatchers.IO){
        currentCoroutineContext().ensureActive()
        val result=runCatching{
            synchronized(cacheLock){if(HttpResponseCache.getInstalled()==null)HttpResponseCache.install(File(c.cacheDir,"osm_view_cache"),64L*1024*1024)}
            val con=URL("https://tile.openstreetmap.org/${key.z}/${key.x}/${key.y}.png").openConnection() as HttpURLConnection
            try{
                con.connectTimeout=5000;con.readTimeout=6500;con.useCaches=true
                con.setRequestProperty("User-Agent","RescueLink/3.3 Android (https://github.com/syedaarishmehdii-ui/RescueLink)")
                if(con.responseCode!=200)null else{
                    val data=con.inputStream.use{input->val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;check(out.size()+n<2_000_000);out.write(buf,0,n)};out.toByteArray()}
                    val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(data,0,data.size,options)
                    val bitmap=if(options.outWidth !in 1..1024||options.outHeight !in 1..1024)null else BitmapFactory.decodeByteArray(data,0,data.size)
                    if(bitmap!=null){
                        val control=con.getHeaderField("Cache-Control").orEmpty().lowercase()
                        val seconds=Regex("max-age=(\\d+)").find(control)?.groupValues?.get(1)?.toLongOrNull()
                        val expiry=if("no-store" in control||"no-cache" in control)0L else (seconds?.times(1000L)?:120000L).coerceIn(0L,120000L)
                        if(expiry>0)tilesMemory.put(key,CachedTile(bitmap,SystemClock.elapsedRealtime()+expiry))
                        MapRasterTile(key,bitmap)
                    }else null
                }
            }finally{con.disconnect()}
        }.getOrNull()
        currentCoroutineContext().ensureActive()
        result
    }
}
// Fetch only requested visible tiles, showing each tile as soon as it arrives.
internal suspend fun loadOnlineTiles(c:Context,keys:List<TileKey>,onTile:(MapRasterTile)->Unit):List<MapRasterTile> = coroutineScope{
    keys.take(48).map{key->async{fetchTile(c,key)?.also(onTile)}}.awaitAll().filterNotNull()
}
