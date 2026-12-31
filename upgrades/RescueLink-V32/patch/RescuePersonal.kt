package com.rescuelink.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.Period
import java.text.DateFormat
import java.util.Date
import kotlin.math.*

private val PersonalRed=Color(0xFFEF253D)
private val personalShape=RoundedCornerShape(22.dp)
private data class Person(val name:String="",val dob:String="",val email:String="",val address:String="",val phone:String="",val notes:String="")
private fun personPrefs(c:Context)=c.getSharedPreferences("rescue_profile_v3",Context.MODE_PRIVATE)
private fun loadPerson(c:Context)=runCatching{JSONObject(personPrefs(c).getString("profile","{}")?:"{}").let{Person(it.optString("name"),it.optString("dob"),it.optString("email"),it.optString("address"),it.optString("phone"),it.optString("notes"))}}.getOrDefault(Person())
private fun savePerson(c:Context,p:Person){personPrefs(c).edit().putString("profile",JSONObject().put("name",p.name).put("dob",p.dob).put("email",p.email).put("address",p.address).put("phone",p.phone).put("notes",p.notes).toString()).apply()}
private fun age(dob:String):Int?=runCatching{val d=LocalDate.parse(dob);val today=LocalDate.now();require(!d.isAfter(today)&&d.isAfter(today.minusYears(130)));Period.between(d,today).years}.getOrNull()
private fun photoFile(c:Context,id:String)=File(c.filesDir,"rescue_${id}.jpg")
private fun readPhoto(c:Context,id:String)=runCatching{BitmapFactory.decodeFile(photoFile(c,id).absolutePath)}.getOrNull()
private suspend fun importPhoto(c:Context,uri:Uri,id:String,maxSide:Int):Bitmap?=withContext(Dispatchers.IO){
    runCatching {
        val resolver=c.contentResolver
        val b=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        resolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,b)}
        require(b.outHeight>0&&b.outWidth>0)
        var sample=1
        while(max(b.outHeight,b.outWidth)/sample>maxSide)sample*=2
        val bmp=resolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}?:error("Image unavailable")
        val target=photoFile(c,id)
        val tmp=File(c.filesDir,"rescue_${id}.tmp")
        try {tmp.outputStream().use{check(bmp.compress(Bitmap.CompressFormat.JPEG,90,it))};check(tmp.renameTo(target))}finally{tmp.delete()}
        bmp
    }.getOrNull()
}
@Composable private fun PersonPage(title:String,subtitle:String,back:(()->Unit)?=null,body:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=19.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(15.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            if(back!=null)IconButton(onClick=back){Text("‹",fontSize=34.sp)}
            Column(Modifier.weight(1f)){Text(title,fontSize=32.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp);Text(subtitle,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }
        body()
    }
}
@Composable private fun PersonPanel(body:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surface,shape=personalShape,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.6f))){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)}
}
@Composable private fun PersonMuted(text:String){Text(text,fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
@Composable private fun PersonButton(text:String,onClick:()->Unit,red:Boolean=false,enabled:Boolean=true){Button(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=49.dp),shape=RoundedCornerShape(14.dp),colors=if(red)ButtonDefaults.buttonColors(containerColor=PersonalRed,contentColor=Color.White)else ButtonDefaults.buttonColors()){Text(text,fontWeight=FontWeight.SemiBold)}}
@Composable private fun PersonField(value:String,change:(String)->Unit,label:String,multi:Boolean=false){OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},singleLine=!multi,minLines=if(multi)2 else 1,shape=RoundedCornerShape(13.dp))}

@Composable fun ProfileAvatar(c:RescueController,open:()->Unit){
    val photo=remember{readPhoto(c.activity,"avatar")}
    val initials=remember{loadPerson(c.activity).name.trim().split(Regex("\\s+")).filter{it.isNotBlank()}.take(2).joinToString(""){it.take(1).uppercase()}}
    IconButton(onClick=open,modifier=Modifier.size(48.dp)){
        Box(Modifier.size(43.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
            if(photo!=null)Image(photo.asImageBitmap(),"Open profile",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            else Text(initials.ifBlank{"Profile"},fontSize=if(initials.isBlank())9.sp else 16.sp,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable fun PersonalProfile(c:RescueController)=PersonPage("Profile","Your personal information"){
    val saved=remember{loadPerson(c.activity)}
    val health=remember{loadHealthDetails(c.activity)}
    var disabilitySelection by remember{mutableStateOf(health.disabilities)}
    var disabilityNotes by rememberSaveable{mutableStateOf(health.disabilityNotes)}
    var assistance by rememberSaveable{mutableStateOf(health.assistance)}
    var name by rememberSaveable{mutableStateOf(saved.name)};var dob by rememberSaveable{mutableStateOf(saved.dob)}
    var email by rememberSaveable{mutableStateOf(saved.email)};var phone by rememberSaveable{mutableStateOf(saved.phone)}
    var address by rememberSaveable{mutableStateOf(saved.address)};var notes by rememberSaveable{mutableStateOf(saved.notes)}
    var avatar by remember{mutableStateOf(readPhoto(c.activity,"avatar"))}
    var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)scope.launch{busy=true;val img=importPhoto(c.activity,uri,"avatar",900);if(img!=null)avatar=img else c.toast("Could not import profile photo");busy=false}}
    PersonPanel {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            Box(Modifier.size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
                avatar?.let{Image(it.asImageBitmap(),"Profile photo",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}?:Text(name.trim().take(1).uppercase().ifBlank{"R"},fontWeight=FontWeight.Bold,fontSize=36.sp)
            }
            Column(Modifier.weight(1f)){Text(name.ifBlank{"Your name"},fontSize=22.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis);PersonMuted(age(dob)?.let{"Age $it"}?:"Add your date of birth");TextButton(onClick={gallery.launch("image/*")},enabled=!busy){Text(if(avatar==null)"Add photo" else "Change photo")}}
            IconButton(onClick={c.toggleTheme()}){Text(if(c.dark)"☀" else "☾",fontSize=24.sp)}
        }
        if(avatar!=null)TextButton(onClick={photoFile(c.activity,"avatar").delete();avatar=null}){Text("Remove photo")}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    PersonPanel{
        PersonField(name,{name=it},"Full name")
        PersonField(dob,{dob=it},"Date of birth (YYYY-MM-DD)")
        PersonMuted(age(dob)?.let{"Age calculated automatically: $it"}?:"Age is calculated from date of birth.")
        PersonField(email,{email=it},"Email address")
        PersonField(phone,{phone=it},"Phone number")
        PersonField(address,{address=it},"Address",true)
        PersonField(notes,{notes=it},"Optional profile notes",true)
        PersonButton("Save profile",{
            when{
                dob.isNotBlank()&&age(dob)==null->c.toast("Enter a valid birth date, e.g. 2006-06-15")
                email.isNotBlank()&&!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()->c.toast("Enter a valid email")
                else->{savePerson(c.activity,Person(name.trim().take(120),dob.trim(),email.trim().take(180),phone.trim().take(40),address.trim().take(300),notes.trim().take(500)));c.toast("Profile saved")}
            }
        })
        PersonMuted("Profile and photos are stored on this device only. Your address and email are not sent with SOS or to the AI service.")
    }
    PersonPanel{
        Text("Disability and accessibility",fontSize=19.sp,fontWeight=FontWeight.Bold)
        PersonMuted("Optional. Select any applicable categories or leave blank. This is your own information, not an assessment or official disability record.")
        HealthChoiceList(disabilityOptions,disabilitySelection,{disabilitySelection=it})
        PersonField(disabilityNotes,{disabilityNotes=it.take(500)},"Disability details",true)
        PersonField(assistance,{assistance=it.take(500)},"Assistance needs (e.g. wheelchair, sign language)",true)
        PersonButton("Save accessibility details",{
            val current=loadHealthDetails(c.activity)
            saveHealthDetails(c.activity,current.copy(disabilities=disabilitySelection,disabilityNotes=disabilityNotes,assistance=assistance))
            c.toast("Accessibility details saved")
        })
        PersonMuted("These details are included in your personal health summary PDF only when you choose to export it.")
    }
}

@Composable internal fun PremiumCardShortcut(c:RescueController,open:()->Unit){
    val person=remember{loadPerson(c.activity)}
    val numbers=remember{getIdentityNumbers(c.activity)}
    val photo=remember{readPhoto(c.activity,"avatar")}
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(listOf(Color(0xFF32343A),Color(0xFF0B0B0D)))).border(1.dp,Color(0xFF55555B),RoundedCornerShape(23.dp)).clickable(onClick=open).padding(16.dp)){
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Image(androidx.compose.ui.res.painterResource(R.drawable.rescuelink_logo),"Health card",Modifier.size(32.dp));Spacer(Modifier.width(7.dp))
                Text("My health card",color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text("›",color=Color.White,fontSize=24.sp)
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF41434A)),contentAlignment=Alignment.Center){if(photo!=null)Image(photo.asImageBitmap(),"Profile",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)else Text("+",color=Color.White,fontSize=22.sp)}
                Column(Modifier.weight(1f)){Text(c.medical.name.ifBlank{person.name.ifBlank{"Add your details"}},color=Color.White,fontWeight=FontWeight.SemiBold,fontSize=16.sp,maxLines=1);Text("Blood group · "+c.medical.blood.ifBlank{"—"},color=Color.LightGray,fontSize=12.sp)}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){Text("Aadhaar "+maskNumber(numbers.aadhaar),fontSize=10.sp,color=Color.LightGray,modifier=Modifier.weight(1f));Text("ABHA "+maskNumber(numbers.abha),fontSize=10.sp,color=Color.LightGray,modifier=Modifier.weight(1f))}
            Text("Tap to open personal card",fontSize=10.sp,color=Color.LightGray)
        }
    }
}

@Composable fun MedicalIdentityPage(c:RescueController,back:()->Unit)=PersonPage("Medical ID","Private health card",back){
    val person=remember{loadPerson(c.activity)}
    val health=remember{loadHealthDetails(c.activity)}
    var conditionSelection by remember{mutableStateOf(health.conditions)}
    var conditionNotes by rememberSaveable{mutableStateOf(health.conditionNotes)}
    var medications by rememberSaveable{mutableStateOf(health.medications)}
    var care by rememberSaveable{mutableStateOf(health.care)}
    val draftHealth=health.copy(conditions=conditionSelection,conditionNotes=conditionNotes,medications=medications,care=care)
    var name by rememberSaveable{mutableStateOf(c.medical.name.ifBlank{person.name})}
    var blood by rememberSaveable{mutableStateOf(c.medical.blood)}
    var allergies by rememberSaveable{mutableStateOf(c.medical.allergies)}
    var notes by rememberSaveable{mutableStateOf(c.medical.notes)}
    var avatar by remember{mutableStateOf(readPhoto(c.activity,"avatar"))}
    var faceBack by rememberSaveable{mutableStateOf(false)}
    var numbers by remember{mutableStateOf(getIdentityNumbers(c.activity))}
    var revealNumbers by remember{mutableStateOf(false)}
    var confirmReveal by remember{mutableStateOf(false)}
    DisposableEffect(Unit){
        val window=c.activity.window
        val already=(window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        onDispose{if(!already)window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)}
    }
    val rotation by animateFloatAsState(targetValue=if(faceBack)180f else 0f,animationSpec=tween(480),label="health card flip")
    val actualBack=rotation>=90f
    Text("RescueLink personal health card",fontWeight=FontWeight.SemiBold)
    Box(Modifier.fillMaxWidth().aspectRatio(1.35f).graphicsLayer{rotationY=rotation;cameraDistance=15*density}.clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(listOf(Color(0xFF282B30),Color(0xFF090A0B),Color(0xFF202124)))).border(1.dp,Color(0xFF62646A),RoundedCornerShape(23.dp)).clickable{faceBack=!faceBack},contentAlignment=Alignment.Center){
        Box(Modifier.fillMaxSize().graphicsLayer{rotationY=if(actualBack)180f else 0f}){
            if(!actualBack)Column(Modifier.fillMaxSize().padding(15.dp),verticalArrangement=Arrangement.SpaceBetween){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Image(androidx.compose.ui.res.painterResource(R.drawable.rescuelink_logo),"RescueLink",Modifier.size(30.dp))
                    Spacer(Modifier.width(6.dp));Text("RescueLink",color=Color.White,fontWeight=FontWeight.Bold,fontSize=17.sp)
                    Spacer(Modifier.weight(1f));Text("HEALTH CARD",fontSize=9.sp,color=Color.LightGray,letterSpacing=.6.sp)
                }
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF424247)),contentAlignment=Alignment.Center){
                        if(avatar!=null)Image(avatar!!.asImageBitmap(),"Portrait",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                        else Text(name.take(1).uppercase().ifBlank{"+"},color=Color.White,fontSize=25.sp)
                    }
                    Column(Modifier.weight(1f)){
                        Text(name.ifBlank{"Your name"},color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(age(person.dob)?.let{"Age $it"}?:"Age not entered",color=Color.LightGray,fontSize=11.sp)
                        Text("Blood group · "+blood.ifBlank{"—"},color=Color.White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color=Color(0xFF4C4D50))
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    Column(Modifier.weight(1f)){Text("AADHAAR",fontSize=9.sp,color=Color.LightGray);Text(if(revealNumbers)numbers.aadhaar.ifBlank{"Not entered"}else maskNumber(numbers.aadhaar),fontSize=12.sp,color=Color.White,maxLines=1)}
                    Column(Modifier.weight(1f)){Text("ABHA",fontSize=9.sp,color=Color.LightGray);Text(if(revealNumbers)numbers.abha.ifBlank{"Not entered"}else maskNumber(numbers.abha),fontSize=12.sp,color=Color.White,maxLines=1)}
                }
                Text("SELF-REPORTED · NOT AN OFFICIAL ID",fontSize=8.sp,color=Color.LightGray,letterSpacing=.5.sp)
            }else Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text("Emergency information",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)
                Text("Allergies: "+allergies.ifBlank{"Not entered"},color=Color.White,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text("Conditions: "+conditionText(draftHealth).ifBlank{conditionNotes.ifBlank{"Not entered"}},color=Color.White,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text("Medicines: "+medications.ifBlank{"Not entered"},color=Color.White,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(disabilityText(health).isNotBlank()||health.assistance.isNotBlank())Text("Accessibility: "+listOf(disabilityText(health),health.assistance).filter{it.isNotBlank()}.joinToString(" · "),color=Color.LightGray,fontSize=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(c.contacts.firstOrNull()?.let{"Contact: ${it.name} · ${it.phone}"}?:"No emergency contact saved",color=Color.LightGray,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        OutlinedButton(onClick={faceBack=!faceBack},modifier=Modifier.weight(1f)){Text(if(faceBack)"Show front" else "Flip card")}
        OutlinedButton(onClick={if(revealNumbers)revealNumbers=false else confirmReveal=true},modifier=Modifier.weight(1f),enabled=numbers.aadhaar.isNotBlank()||numbers.abha.isNotBlank()){Text(if(revealNumbers)"Hide numbers"else"Reveal numbers")}
    }
    if(confirmReveal)AlertDialog(onDismissRequest={confirmReveal=false},title={Text("Reveal private numbers?")},text={Text("Only show your own ID numbers to someone you trust. They are masked by default and are not included in exported PDFs.")},confirmButton={Button(onClick={confirmReveal=false;revealNumbers=true;faceBack=false}){Text("Reveal")}},dismissButton={TextButton(onClick={confirmReveal=false}){Text("Cancel")}})
    PrivateIdentityPanel(c,numbers,{numbers=it;revealNumbers=false})
    PersonPanel{
        Text("Medical information",fontWeight=FontWeight.Bold,fontSize=18.sp)
        PersonField(name,{name=it},"Name");PersonField(blood,{blood=it},"Blood group (if known)");PersonField(allergies,{allergies=it},"Allergies",true);PersonField(notes,{notes=it},"Medical notes",true)
        Text("Known medical conditions",fontSize=17.sp,fontWeight=FontWeight.SemiBold)
        PersonMuted("Only select conditions you know you have. Leaving a field blank does not mean you have no medical condition.")
        HealthChoiceList(conditionOptions,conditionSelection,{conditionSelection=it})
        PersonField(conditionNotes,{conditionNotes=it.take(500)},"Other conditions or details",true)
        PersonField(medications,{medications=it.take(500)},"Current medicines (optional)",true)
        PersonField(care,{care=it.take(500)},"Care instructions / preferences",true)
        PersonMuted("Accessibility: "+listOf(disabilityText(health),health.disabilityNotes,health.assistance).filter{it.isNotBlank()}.joinToString(" · ").ifBlank{"Not provided. Edit from Profile."})
        PersonButton("Save medical ID",{
            c.saveMedical(Medical(name.take(120),blood.take(40),allergies.take(500),notes.take(500)))
            val current=loadHealthDetails(c.activity)
            saveHealthDetails(c.activity,current.copy(conditions=conditionSelection,conditionNotes=conditionNotes,medications=medications,care=care))
            c.toast("Medical ID saved")
        })
        PersonMuted("Editable private record, not a verified medical document. Card content is not shared through SOS, dashboard or AI.")
    }
    HealthSummaryExport(c,HealthExportInput(name,person.dob,age(person.dob)?.toString().orEmpty(),Medical(name,blood,allergies,notes),draftHealth,c.contacts))
}

private fun date(ms:Long)=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(ms))
private fun timeSpan(ms:Long):String{val s=ms.coerceAtLeast(0)/1000;return if(s>=3600)"${s/3600}h ${s%3600/60}m" else "${s/60}m ${s%60}s"}
@Composable fun UsefulActivity(c:RescueController)=PersonPage("Activity","Safety history and status"){
    val active=c.incidents.count{it.ended==0L};val resolved=c.incidents.size-active
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        listOf("Active SOS" to active,"Resolved" to resolved,"Contacts" to c.contacts.size).forEach{(label,value)->Surface(Modifier.weight(1f),shape=RoundedCornerShape(17.dp),color=MaterialTheme.colorScheme.surface){Column(Modifier.padding(12.dp)){Text(value.toString(),fontWeight=FontWeight.Bold,fontSize=27.sp,color=if(label=="Active SOS"&&value>0)PersonalRed else MaterialTheme.colorScheme.onSurface);Text(label,fontSize=11.sp)}}}
    }
    PersonPanel{
        Text("Safety status",fontWeight=FontWeight.Bold,fontSize=18.sp)
        PersonMuted("Location: "+(c.fix?.let{"Last update ${date(it.time)}"}?:c.gpsStatus))
        PersonMuted("Offline maps: ${c.maps.regions.size} region(s) • ${"%.1f".format(c.maps.regions.sumOf{it.bytes}/1048576.0)} MB")
        PersonMuted("Live tracking: "+if(RescueTrackingService.running)"Recording local trail" else "Not recording")
        PersonMuted("Emergency SMS: ${c.smsStatus}")
    }
    if(c.incidents.isEmpty())PersonPanel{Text("No incidents yet",fontWeight=FontWeight.Bold);PersonMuted("When SOS is activated, its time, duration and status will appear here.")}
    c.incidents.forEach{incident->PersonPanel{
        Row(verticalAlignment=Alignment.CenterVertically){Text(incident.kind,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text(if(incident.ended==0L)"ACTIVE" else "RESOLVED",color=if(incident.ended==0L)PersonalRed else Color(0xFF41BD84),fontSize=11.sp,fontWeight=FontWeight.Bold)}
        PersonMuted("Started: ${date(incident.time)}")
        PersonMuted("Duration: ${timeSpan((if(incident.ended>0)incident.ended else c.now)-incident.time)}")
        if(incident.ended>0)PersonMuted("Ended: ${date(incident.ended)}")
    }}
    if(c.incidents.isNotEmpty())PersonButton("Share incident summary",{
        val text=c.incidents.joinToString("\n"){"${it.kind} | ${date(it.time)} | "+if(it.ended==0L)"Active" else "Resolved ${date(it.ended)}"}
        c.open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"RescueLink incident summary\n$text"),"Share summary"))
    })
    if(resolved>0){var ask by remember{mutableStateOf(false)};OutlinedButton(onClick={ask=true},modifier=Modifier.fillMaxWidth()){Text("Clear resolved incidents")};if(ask)AlertDialog(onDismissRequest={ask=false},title={Text("Clear resolved history?")},text={Text("Active incidents will remain.")},confirmButton={Button(onClick={c.clearResolved();ask=false}){Text("Clear")}},dismissButton={TextButton(onClick={ask=false}){Text("Cancel")}})}
}

@Composable fun LiveLocationPage(c:RescueController,back:()->Unit,requestLocation:()->Unit,explore:()->Unit)=PersonPage("Live location","Private GPS tracker",back){
    var confirm by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){RescueTrackingService.loadTrail(c.activity)}
    val notificationPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ok->if(ok)RescueTrackingService.start(c.activity)else c.toast("Notification permission is needed for visible background tracking")}
    val track= if(RescueTrackingService.running) RescueTrackingService.latest ?: c.fix else c.fix ?: RescueTrackingService.latest
    PersonPanel{
        Text(if(RescueTrackingService.running)"Recording live trail" else "Current location",fontWeight=FontWeight.Bold,fontSize=20.sp)
        if(track!=null){
            Text("%.6f, %.6f".format(track.lat,track.lon),fontSize=22.sp,fontWeight=FontWeight.SemiBold)
            PersonMuted("Accuracy ±${track.accuracy.toInt()} m • ${date(track.time)}")
            PersonMuted(if(c.now-track.time>120000)"Last known position — not a fresh GPS fix." else "Recent GPS fix")
            PersonButton("Share current position",{
                val f=track
                c.open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"My last GPS location: https://maps.google.com/?q=${f.lat},${f.lon} (recorded ${date(f.time)}, accuracy ±${f.accuracy.toInt()} m)"),"Share location"))
            })
        }else PersonMuted(c.gpsStatus)
        OutlinedButton(onClick=requestLocation,modifier=Modifier.fillMaxWidth()){Text("Grant / refresh GPS permission")}
    }
    PersonPanel{
        Text("Record journey",fontWeight=FontWeight.Bold)
        PersonMuted("Optional private background tracking continues while the screen is off, with a visible notification and Stop button. It stores a limited local trail, not a public tracking link.")
        PersonButton(if(RescueTrackingService.running)"Stop recording" else "Start live tracking",{
            if(RescueTrackingService.running)RescueTrackingService.stop(c.activity)
            else if(!c.hasLocation())requestLocation() else confirm=true
        },red=RescueTrackingService.running)
        if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Start background GPS recording?")},text={Text("Your location will be recorded locally until you tap Stop. Tracking uses battery. Do not use this as a guaranteed emergency service.")},confirmButton={Button(onClick={confirm=false;if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(c.activity,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)else RescueTrackingService.start(c.activity)}){Text("Start")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
        PersonMuted(RescueTrackingService.status)
    }
    val trail=RescueTrackingService.trail
    PersonPanel{
        Text("Recorded trail",fontWeight=FontWeight.Bold)
        val distance=trail.zipWithNext().sumOf{(a,b)->meters(Point(a.lat,a.lon),Point(b.lat,b.lon))}
        PersonMuted("${trail.size} recorded points • ${distanceLabel(distance)} estimated trail distance")
        val gridColor=MaterialTheme.colorScheme.outline
        val pathColor=MaterialTheme.colorScheme.onSurface
        Canvas(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.background)){
            for(i in 0..8){val x=i*size.width/8;val y=i*size.height/8;drawLine(gridColor,Offset(x,0f),Offset(x,size.height));drawLine(gridColor,Offset(0f,y),Offset(size.width,y))}
            if(trail.isNotEmpty()){
                val minLat=trail.minOf{it.lat};val minLon=trail.minOf{it.lon};val latspan=(trail.maxOf{it.lat}-minLat).coerceAtLeast(.0001);val lonspan=(trail.maxOf{it.lon}-minLon).coerceAtLeast(.0001)
                fun project(f:Fix)=Offset((12+(size.width-24)*(f.lon-minLon)/lonspan).toFloat(),(size.height-12-(size.height-24)*(f.lat-minLat)/latspan).toFloat())
                trail.zipWithNext().forEach{(a,b)->drawLine(pathColor,project(a),project(b),2.dp.toPx())};drawCircle(PersonalRed,5.dp.toPx(),project(trail.last()))
            }
        }
        PersonMuted("Trail preview, not a street map. GPS positions may be inaccurate.")
        OutlinedButton(onClick={RescueTrackingService.clear(c.activity)},enabled=!RescueTrackingService.running,modifier=Modifier.fillMaxWidth()){Text("Clear local trail")}
    }
    PersonButton("Open offline maps and place search",explore)
}
