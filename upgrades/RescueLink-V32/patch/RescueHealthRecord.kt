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
private val labels=mapOf(
    "title" to Words("Personal health summary","ذاتی صحت کا خلاصہ","व्यक्तिगत स्वास्थ्य सारांश","వ్యక్తిగత ఆరోగ్య వివరాలు"),
    "subtitle" to Words("Self-reported • Not a medical certificate","ذاتی فراہم کردہ معلومات • طبی سرٹیفکیٹ نہیں","स्वयं दी गई जानकारी • चिकित्सा प्रमाणपत्र नहीं","స్వయంగా అందించిన వివరాలు • వైద్య ధృవపత్రం కాదు"),
    "name" to Words("Full name","پورا نام","पूरा नाम","పూర్తి పేరు"),
    "dob" to Words("Date of birth","تاریخ پیدائش","जन्म तिथि","పుట్టిన తేదీ"),
    "age" to Words("Age (years)","عمر (سال)","आयु (वर्ष)","వయస్సు (సంవత్సరాలు)"),
    "blood" to Words("Blood group (self-reported)","خون کا گروپ (ذاتی معلومات)","रक्त समूह (स्वयं बताया गया)","రక్త గ్రూపు (స్వయంగా తెలిపినది)"),
    "condition" to Words("Known medical conditions","معلوم طبی بیماریاں","ज्ञात चिकित्सीय स्थितियाँ","తెలిసిన వైద్య పరిస్థితులు"),
    "conditionNotes" to Words("Other medical conditions / details","دیگر طبی بیماریاں / تفصیلات","अन्य चिकित्सीय स्थितियाँ / विवरण","ఇతర వైద్య పరిస్థితులు / వివరాలు"),
    "disability" to Words("Disability / accessibility","معذوری / رسائی","दिव्यांगता / सुगम्यता","వైకల్యం / సౌలభ్యం"),
    "disabilityNotes" to Words("Disability details","معذوری کی تفصیلات","दिव्यांगता का विवरण","వైకల్య వివరాలు"),
    "assistance" to Words("Assistance needs","مدد کی ضروریات","सहायता की आवश्यकताएँ","సహాయ అవసరాలు"),
    "allergies" to Words("Allergies","الرجی","एलर्जी","అలెర్జీలు"),
    "medications" to Words("Current medicines (as reported)","موجودہ ادویات (ذاتی معلومات)","वर्तमान दवाएँ (स्वयं बताई गई)","ప్రస్తుతం వాడుతున్న మందులు"),
    "care" to Words("Care instructions / preferences","دیکھ بھال کی ہدایات / ترجیحات","देखभाल के निर्देश / प्राथमिकताएँ","సంరక్షణ సూచనలు / ప్రాధాన్యతలు"),
    "notes" to Words("Other medical notes","دیگر طبی نوٹس","अन्य चिकित्सीय विवरण","ఇతర వైద్య గమనికలు"),
    "contact" to Words("Emergency contacts","ہنگامی رابطے","आपातकालीन संपर्क","అత్యవసర సంప్రదింపులు"),
    "date" to Words("Exported","برآمد کی تاریخ","निर्यात की तिथि","ఎగుమతి తేదీ"),
    "missing" to Words("Not provided","فراہم نہیں کیا گیا","जानकारी नहीं दी गई","సమాచారం ఇవ్వలేదు"),
    "footer" to Words("Personal use. Verify information with the individual or clinician. Free text is shown as entered.","ذاتی استعمال۔ معلومات فرد یا معالج سے تصدیق کریں۔ آزاد متن اصل زبان میں ہے۔","व्यक्तिगत उपयोग। व्यक्ति या चिकित्सक से जानकारी सत्यापित करें। स्वतंत्र पाठ मूल भाषा में है।","వ్యక్తిగత ఉపయోగం. వివరాలను వ్యక్తి లేదా వైద్యునితో నిర్ధారించండి. స్వేచ్ఛా వచనం అసలు భాషలో ఉంటుంది।")
)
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
private fun tr(key:String,l:RecordLanguage)=labels.getValue(key).get(l)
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

internal data class HealthExportInput(
    val name:String,val dob:String,val age:String,val medical:Medical,val details:HealthDetails,
    val contacts:List<Trusted>,val exportedAt:Long=System.currentTimeMillis()
)
private fun rows(input:HealthExportInput,l:RecordLanguage):List<Pair<String,String>> {
    val d=input.details
    val base=listOf(
        "name" to input.name,
        "dob" to input.dob,
        "age" to input.age,
        "blood" to input.medical.blood,
        "condition" to choiceText(d.conditions,conditionWords,l),
        "conditionNotes" to d.conditionNotes,
        "disability" to choiceText(d.disabilities,disabilityWords,l),
        "disabilityNotes" to d.disabilityNotes,
        "assistance" to d.assistance,
        "allergies" to input.medical.allergies,
        "medications" to d.medications,
        "care" to d.care,
        "notes" to input.medical.notes
    ).toMutableList()
    if(input.contacts.isNotEmpty())base.add("contact" to input.contacts.take(3).joinToString("\n"){it.name.take(100)+" · "+it.phone.take(40)})
    return base.map{(key,value)->tr(key,l) to value.trim().take(600).ifBlank{tr("missing",l)}}
}

private fun writeHealthPdf(context:Context,uri:Uri,input:HealthExportInput,l:RecordLanguage){
    val pdf=PdfDocument()
    val pageWidth=595;val pageHeight=842;val margin=36f;val inner=pageWidth-72
    val black=android.graphics.Color.rgb(23,24,27)
    val muted=android.graphics.Color.rgb(83,86,92)
    val red=android.graphics.Color.rgb(208,35,52)
    val gray=android.graphics.Color.rgb(232,233,235)
    val brush=Paint(Paint.ANTI_ALIAS_FLAG)
    val loc=Locale.forLanguageTag(l.tag)
    fun layout(text:String,size:Float,bold:Boolean,color:Int,width:Int,localized:Boolean):StaticLayout{
        val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
            textSize=size;this.color=color;typeface=Typeface.create("sans-serif",if(bold)Typeface.BOLD else Typeface.NORMAL)
            textLocale=loc
        }
        return StaticLayout.Builder.obtain(text,0,text.length,paint,width).setIncludePad(true)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f,1f)
            .setTextDirection(if(l.rtl&&localized)TextDirectionHeuristics.RTL else if(l.rtl)TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .build()
    }
    fun draw(canvas:Canvas,block:StaticLayout,x:Float,y:Float):Float{
        canvas.save();canvas.translate(x,y);block.draw(canvas);canvas.restore();return y+block.height
    }
    fun mark(canvas:Canvas,x:Float,y:Float){
        brush.color=red;canvas.drawRoundRect(x,y,x+28,y+28,7f,7f,brush)
        brush.color=android.graphics.Color.WHITE;canvas.drawRect(x+12,y+6,x+16,y+22,brush);canvas.drawRect(x+6,y+12,x+22,y+16,brush)
    }
    var page:PdfDocument.Page?=null
    var number=0
    var y=0f
    val footer=layout(tr("footer",l),9f,false,muted,inner,true)
    val bottom=pageHeight-margin-footer.height-36f
    fun end(){
        val p=page?:return
        val canvas=p.canvas
        brush.color=gray;canvas.drawRect(margin,bottom+8,pageWidth-margin,bottom+9,brush)
        draw(canvas,footer,margin,bottom+14)
        draw(canvas,layout("RescueLink  •  "+number,9f,false,muted,inner,false),margin,pageHeight-29f)
        pdf.finishPage(p);page=null
    }
    fun begin(){
        number++
        val p=pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth,pageHeight,number).create())
        page=p
        val canvas=p.canvas
        canvas.drawColor(android.graphics.Color.WHITE)
        mark(canvas,margin,margin)
        draw(canvas,layout("RescueLink",17f,true,black,inner-39,false),margin+39,margin+1)
        y=draw(canvas,layout(tr("title",l),23f,true,black,inner,true),margin,margin+40)+5
        y=draw(canvas,layout(tr("subtitle",l),10.5f,true,red,inner,true),margin,y)+7
        val date=DateFormat.getDateInstance(DateFormat.MEDIUM,loc).format(Date(input.exportedAt))
        y=draw(canvas,layout(tr("date",l)+": "+date,10.5f,false,muted,inner,true),margin,y)+13
        brush.color=red;canvas.drawRect(margin,y,pageWidth-margin,y+2,brush);y+=13
    }
    try{
        begin()
        rows(input,l).forEach{(label,value)->
            val h=layout(label,10.5f,true,muted,inner-24,true)
            val v=layout(value,13f,false,black,inner-24,false)
            val height=h.height+v.height+25f
            if(y+height>bottom){end();begin()}
            val canvas=checkNotNull(page).canvas
            brush.color=android.graphics.Color.rgb(247,248,249)
            canvas.drawRoundRect(margin,y,pageWidth-margin,y+height,8f,8f,brush)
            val next=draw(canvas,h,margin+12,y+9)
            draw(canvas,v,margin+12,next+2)
            y+=height+6
        }
        end()
        context.contentResolver.openOutputStream(uri,"w")?.use{pdf.writeTo(it)}?:error("Cannot open file")
    }finally{
        if(page!=null)runCatching{end()}
        pdf.close()
    }
}

@Composable internal fun HealthSummaryExport(c:RescueController,input:HealthExportInput) {
    var lang by rememberSaveable{mutableStateOf(RecordLanguage.EN.name)}
    val l=RecordLanguage.valueOf(lang)
    var includeContacts by rememberSaveable{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)}
    var pending by remember{mutableStateOf<Pair<HealthExportInput,RecordLanguage>?>(null)}
    val scope=rememberCoroutineScope()
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
        val request=pending;pending=null
        if(uri!=null&&request!=null)scope.launch{
            busy=true
            val result=withContext(Dispatchers.IO){runCatching{writeHealthPdf(c.activity,uri,request.first,request.second)}}
            busy=false
            c.toast(if(result.isSuccess)"Health summary PDF saved"else"PDF could not be saved")
        }
    }
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(23.dp),color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("Personal health summary",fontSize=20.sp,fontWeight=FontWeight.Bold)
            Text("Create a multilingual PDF from the current form. Labels and selected conditions are translated; your own names, medication names and free text remain as entered.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                listOf(RecordLanguage.EN,RecordLanguage.UR).forEach{choice->OutlinedButton(onClick={lang=choice.name},modifier=Modifier.weight(1f),enabled=!busy){Text(if(l==choice)"✓ "+choice.display else choice.display)}}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                listOf(RecordLanguage.HI,RecordLanguage.TE).forEach{choice->OutlinedButton(onClick={lang=choice.name},modifier=Modifier.weight(1f),enabled=!busy){Text(if(l==choice)"✓ "+choice.display else choice.display)}}
            }
            CompositionLocalProvider(LocalLayoutDirection provides if(l.rtl)LayoutDirection.Rtl else LayoutDirection.Ltr){
                Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=Color.White,contentColor=Color(0xFF17181B),border=BorderStroke(1.dp,Color(0xFFE1E1E4))){
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text("RescueLink",fontWeight=FontWeight.Bold,color=Color(0xFFD82334))
                        Text(tr("title",l),fontWeight=FontWeight.Bold,fontSize=19.sp)
                        Text(tr("subtitle",l),fontSize=11.sp,color=Color(0xFF8C2430))
                        HorizontalDivider(color=Color(0xFFE0E0E2))
                        val visible=rows(input,l).filterIndexed{idx,_->idx in listOf(0,2,3,4,6,9)}
                        visible.forEach{(label,value)->Text(label,fontSize=11.sp,color=Color(0xFF65686C));Text(value,fontSize=14.sp,fontWeight=FontWeight.Medium,maxLines=4)}
                    }
                }
            }
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=includeContacts,onCheckedChange={includeContacts=it},enabled=!busy);Text("Include up to 3 saved emergency contacts",fontSize=13.sp,modifier=Modifier.weight(1f))}
            Text("Preview is abbreviated; the PDF includes all medical fields. No Aadhaar or ABHA image or number, location, address, email, or wearable measurements are included automatically.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick={confirm=true},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(14.dp)){Text(if(busy)"Creating PDF…" else "Download PDF")}
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Export private health information?")},text={Text("This creates a personal, self-reported health summary, not an official medical certificate. A saved PDF can be read by anyone you share it with. Review the information, filename and destination before sharing.")},confirmButton={Button(onClick={
        confirm=false
        pending=input.copy(contacts=if(includeContacts)input.contacts else emptyList(),exportedAt=System.currentTimeMillis()) to l
        launcher.launch("RescueLink-Health-Summary-"+l.tag+".pdf")
    }){Text("Choose save location")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
}
