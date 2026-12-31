package com.rescuelink.app

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ConversationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private fun model(context:Context)=File(context.filesDir,"rescue-gemma.litertlm")
private fun cache(context:Context)=File(context.cacheDir,"rescue-vision-cache")
internal fun localVisionInstalled()=true
internal fun localModelPresent(context:Context)=model(context).isFile && model(context).length()>100_000_000
internal fun deleteLocalModel(context:Context) {model(context).delete();cache(context).deleteRecursively()}

internal suspend fun importLocalModel(context:Context,uri:Uri):Unit=withContext(Dispatchers.IO) {
    val resolver=context.contentResolver
    val tmp=File(context.filesDir,"rescue-gemma-import.tmp")
    try {
        val metadata=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use{
            if(it.moveToFirst()) Pair(it.getString(0) ?: "",if(it.isNull(1))0L else it.getLong(1))else Pair("",0L)
        } ?: Pair("",0L)
        require(metadata.first.endsWith(".litertlm",true)){"Choose the compatible .litertlm model"}
        val free=StatFs(context.filesDir.path).availableBytes
        val reserve=500_000_000L
        require(free>metadata.second+reserve && free>reserve)
        require(metadata.second<=5_000_000_000L)
        val input=resolver.openInputStream(uri) ?: error("Cannot read model")
        input.use{source->tmp.outputStream().buffered().use{dest->
            val buf=ByteArray(1024*1024);var bytes=0L
            while(true){val n=source.read(buf);if(n<0)break;bytes+=n;require(bytes<=5_000_000_000L && bytes<free-reserve);dest.write(buf,0,n)}
        }}
        require(tmp.length()>100_000_000L)
        check(tmp.renameTo(model(context))){"Cannot store model"}
        cache(context).deleteRecursively()
    } finally {tmp.delete()}
    Unit
}
internal suspend fun localVision(context:Context,image:ByteArray):String=withContext(Dispatchers.IO) {
    check(localModelPresent(context))
    val cacheDir=cache(context).apply{mkdirs()}
    val config=EngineConfig(modelPath=model(context).absolutePath,backend=Backend.CPU(),visionBackend=Backend.GPU(),cacheDir=cacheDir.absolutePath)
    Engine(config).use{engine->
        engine.initialize()
        engine.createConversation(ConversationConfig(maxOutputToken=24)).use{conversation->
            val message=conversation.sendMessage(Contents.of(Content.ImageBytes(image),Content.Text(VISION_PROMPT)))
            categoryOnly(message.text.orEmpty())
        }
    }
}
