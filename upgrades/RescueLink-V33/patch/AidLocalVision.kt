package com.rescuelink.app

import android.content.Context
import android.net.Uri

// Baseline build deliberately keeps the large native inference runtime optional.
internal fun localVisionInstalled()=false
internal fun localModelPresent(context:Context)=false
internal fun deleteLocalModel(context:Context) {}
internal suspend fun importLocalModel(context:Context,uri:Uri) { error("Optional LiteRT-LM engine not installed") }
internal suspend fun localVision(context:Context,image:ByteArray):String=error("Optional LiteRT-LM engine not installed")
