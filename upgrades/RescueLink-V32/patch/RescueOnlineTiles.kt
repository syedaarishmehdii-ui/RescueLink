package com.rescuelink.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.http.HttpResponseCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// Ordinary viewport-only interactive requests. No API for downloading/bulk caching these tiles.
internal suspend fun loadOnlineTiles(c:Context,keys:List<TileKey>):List<MapRasterTile> = withContext(Dispatchers.IO){
    runCatching{
        if(HttpResponseCache.getInstalled()==null)HttpResponseCache.install(File(c.cacheDir,"osm_view_cache"),64L*1024*1024)
    }
    val result=mutableListOf<MapRasterTile>()
    for(key in keys.take(48)){
        currentCoroutineContext().ensureActive()
        val bitmap=runCatching{
            val con=URL("https://tile.openstreetmap.org/${key.z}/${key.x}/${key.y}.png").openConnection() as HttpURLConnection
            try{
                con.connectTimeout=7000;con.readTimeout=7000;con.useCaches=true
                con.setRequestProperty("User-Agent","RescueLink/3.2 Android (https://github.com/syedaarishmehdii-ui/RescueLink)")
                if(con.responseCode!=200)null
                else{
                    val data=con.inputStream.use{input->val out=ByteArrayOutputStream();val buf=ByteArray(8192);while(true){val n=input.read(buf);if(n<0)break;check(out.size()+n<2_000_000);out.write(buf,0,n)};out.toByteArray()}
                    val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(data,0,data.size,options)
                    if(options.outWidth !in 1..1024||options.outHeight !in 1..1024)null else BitmapFactory.decodeByteArray(data,0,data.size)
                }
            }finally{con.disconnect()}
        }.getOrNull()
        if(bitmap!=null)result.add(MapRasterTile(key,bitmap))
    }
    result
}
