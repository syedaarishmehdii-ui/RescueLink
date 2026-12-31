package com.rescuelink.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal data class TilePackInfo(val bytes:Long,val min:Int,val max:Int)
internal data class TileKey(val z:Int,val x:Int,val y:Int)
internal data class MapRasterTile(val key:TileKey,val bitmap:Bitmap)
private fun tileFile(c:Context)=File(c.filesDir,"rescuelink_world.mbtiles")
private fun verify(file:File):TilePackInfo?=runCatching{
    if(!file.isFile)return null
    SQLiteDatabase.openDatabase(file.absolutePath,null,SQLiteDatabase.OPEN_READONLY).use{db->
        val levels=db.rawQuery("SELECT MIN(zoom_level), MAX(zoom_level) FROM tiles",null).use{cursor->
            check(cursor.moveToFirst()&&!cursor.isNull(0));cursor.getInt(0) to cursor.getInt(1)
        }
        check(levels.first in 0..22 && levels.second in levels.first..22)
        val sample=db.rawQuery("SELECT tile_data FROM tiles LIMIT 1",null).use{cursor->check(cursor.moveToFirst());cursor.getBlob(0)}
        check(sample.size<=3_000_000)
        val b=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(sample,0,sample.size,b)
        check(b.outWidth in 1..1024&&b.outHeight in 1..1024)
        TilePackInfo(file.length(),levels.first,levels.second)
    }
}.getOrNull()
internal suspend fun readPackInfo(c:Context)=withContext(Dispatchers.IO){verify(tileFile(c))}
internal suspend fun importTilePack(c:Context,uri:Uri):TilePackInfo=withContext(Dispatchers.IO){
    val dest=tileFile(c);val temp=File(c.filesDir,"rescuelink_map_import.tmp")
    try{
        val available=StatFs(c.filesDir.absolutePath).availableBytes-300_000_000L
        check(available>0){"Not enough storage"}
        c.contentResolver.openInputStream(uri)?.use{input->
            temp.outputStream().buffered().use{output->
                val buffer=ByteArray(1024*1024);var size=0L
                while(true){val n=input.read(buffer);if(n<0)break;size+=n;check(size<available){"Not enough storage"};output.write(buffer,0,n)}
            }
        }?:error("Unable to open map file")
        val info=verify(temp)?:error("Not a supported raster MBTiles map (PNG, JPEG or WebP tiles)")
        check(temp.renameTo(dest)){"Could not replace map file"}
        info
    }finally{temp.delete()}
}
internal suspend fun deleteTilePack(c:Context)=withContext(Dispatchers.IO){val f=tileFile(c);!f.exists()||f.delete()}
internal suspend fun readTiles(c:Context,keys:List<TileKey>):List<MapRasterTile> = withContext(Dispatchers.IO){
    runCatching {
        SQLiteDatabase.openDatabase(tileFile(c).absolutePath,null,SQLiteDatabase.OPEN_READONLY).use{db->
            keys.take(48).mapNotNull{key->
                val row=(1 shl key.z)-1-key.y
                val bytes=db.rawQuery("SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1",arrayOf(key.z.toString(),key.x.toString(),row.toString())).use{cursor->if(cursor.moveToFirst())cursor.getBlob(0)else null}?:return@mapNotNull null
                if(bytes.size>3_000_000)return@mapNotNull null
                val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                if(bounds.outWidth !in 1..1024||bounds.outHeight !in 1..1024)return@mapNotNull null
                val options=BitmapFactory.Options().apply{inSampleSize=if(maxOf(bounds.outWidth,bounds.outHeight)>512)2 else 1}
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)?.let{MapRasterTile(key,it)}
            }
        }
    }.getOrDefault(emptyList())
}
