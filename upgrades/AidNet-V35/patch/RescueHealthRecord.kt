package com.rescuelink.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal data class HealthDetails(
    val disabilities:Set<String> = emptySet(),
    val disabilityNotes:String = "",
    val assistance:String = "",
    val conditions:Set<String> = emptySet(),
    val conditionNotes:String = "",
    val medications:String = "",
    val care:String = ""
)
private fun prefs(context:Context)=context.getSharedPreferences("rescue_health_details_v31", Context.MODE_PRIVATE)
private fun readSet(j:JSONObject,key:String):Set<String> {
    val a=j.optJSONArray(key) ?: return emptySet()
    return (0 until a.length()).map{a.optString(it)}.filter{it.isNotBlank()}.toSet()
}
internal fun loadHealthDetails(context:Context):HealthDetails=runCatching {
    val j=JSONObject(prefs(context).getString("record","{}")?:"{}")
    HealthDetails(readSet(j,"disabilities"),j.optString("disabilityNotes"),j.optString("assistance"),readSet(j,"conditions"),j.optString("conditionNotes"),j.optString("medications"),j.optString("care"))
}.getOrDefault(HealthDetails())
internal fun saveHealthDetails(context:Context,d:HealthDetails) {
    val j=JSONObject().put("disabilities",JSONArray(d.disabilities.toList())).put("disabilityNotes",d.disabilityNotes.take(500))
        .put("assistance",d.assistance.take(500)).put("conditions",JSONArray(d.conditions.toList()))
        .put("conditionNotes",d.conditionNotes.take(500)).put("medications",d.medications.take(500)).put("care",d.care.take(500))
    prefs(context).edit().putString("record",j.toString()).apply()
}

internal enum class RecordLanguage(val tag:String,val display:String,val rtl:Boolean=false){
    EN("en","English"), UR("ur","اردو",true), HI("hi","हिन्दी"), TE("te","తెలుగు")
}
private data class Words(val en:String,val ur:String,val hi:String,val te:String){
    fun get(l:RecordLanguage)=when(l){RecordLanguage.EN->en;RecordLanguage.UR->ur;RecordLanguage.HI->hi;RecordLanguage.TE->te}
}
private val conditionWords=linkedMapOf(
    "hypertension" to Words("High blood pressure (hypertension)","بلند فشار خون (ہائی بلڈ پریشر)","उच्च रक्तचाप","అధిక రక్తపోటు"),
    "diabetes1" to Words("Type 1 diabetes","ذیابیطس قسم 1","टाइप 1 मधुमेह","టైప్ 1 మధుమేహం"),
    "diabetes2" to Words("Type 2 diabetes","ذیابیطس قسم 2","टाइप 2 मधुमेह","టైప్ 2 మధుమేహం"),
    "diabetesOther" to Words("Diabetes — type unspecified","ذیابیطس — قسم نامعلوم","मधुमेह — प्रकार अज्ञात","మధుమేహం — రకం తెలియదు"),
    "asthma" to Words("Asthma","دمہ","दमा","ఆస్తమా"),
    "heart" to Words("Heart condition","دل کی بیماری","हृदय संबंधी स्थिति","గుండె సంబంధిత పరిస్థితి"),
    "epilepsy" to Words("Epilepsy / seizure disorder","مرگی / دوروں کی بیماری","मिर्गी / दौरे की समस्या","మూర్ఛ / ఫిట్స్ సమస్య"),
    "kidney" to Words("Kidney condition","گردے کی بیماری","गुर्दे की समस्या","మూత్రపిండాల సమస్య"),
    "thyroid" to Words("Thyroid condition","تھائیرائڈ کی بیماری","थायरॉइड की समस्या","థైరాయిడ్ సమస్య"),
    "other" to Words("Other (see details)","دیگر (تفصیلات دیکھیں)","अन्य (विवरण देखें)","ఇతర (వివరాలు చూడండి)")
)
private val disabilityWords=linkedMapOf(
    "mobility" to Words("Mobility / physical disability","حرکت / جسمانی معذوری","गतिशीलता / शारीरिक दिव्यांगता","చలన / శారీరక వైకల్యం"),
    "vision" to Words("Vision disability","بصارت کی معذوری","दृष्टि दिव्यांगता","దృష్టి వైకల్యం"),
    "hearing" to Words("Hearing disability","سماعت کی معذوری","श्रवण दिव्यांगता","వినికిడి వైకల్యం"),
    "speech" to Words("Speech / communication disability","گفتار / ابلاغ کی معذوری","वाणी / संचार संबंधी दिव्यांगता","మాట / సంభాషణ వైకల్యం"),
    "cognitive" to Words("Cognitive / learning disability","ذہنی / سیکھنے کی معذوری","संज्ञानात्मक / सीखने संबंधी दिव्यांगता","జ్ఞాన / అభ్యాస వైకల్యం"),
    "other" to Words("Other (see details)","دیگر (تفصیلات دیکھیں)","अन्य (विवरण देखें)","ఇతర (వివరాలు చూడండి)")
)
internal val conditionOptions:Map<String,String> get()=conditionWords.mapValues{it.value.en}
internal val disabilityOptions:Map<String,String> get()=disabilityWords.mapValues{it.value.en}
private fun choiceText(values:Set<String>,dictionary:Map<String,Words>,l:RecordLanguage)=dictionary.entries.filter{it.key in values}.joinToString(" • "){it.value.get(l)}
internal fun conditionText(d:HealthDetails)=choiceText(d.conditions,conditionWords,RecordLanguage.EN)
internal fun disabilityText(d:HealthDetails)=choiceText(d.disabilities,disabilityWords,RecordLanguage.EN)
@Composable internal fun HealthChoiceList(options:Map<String,String>,selected:Set<String>,onChange:(Set<String>)->Unit) {
    options.forEach{(key,label)->
        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
            Checkbox(checked=key in selected,onCheckedChange={checked->onChange(if(checked)selected+key else selected-key)})
            Text(label,fontSize=14.sp,modifier=Modifier.weight(1f))
        }
    }
}

