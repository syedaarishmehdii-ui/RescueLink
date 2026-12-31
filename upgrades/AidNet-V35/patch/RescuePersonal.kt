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
internal data class Person(val name:String="",val dob:String="",val email:String="",val address:String="",val phone:String="",val notes:String="")
private fun personPrefs(c:Context)=c.getSharedPreferences("rescue_profile_v3",Context.MODE_PRIVATE)
internal fun validPhone(value:String)=value.trim().matches(Regex("^\\+?[0-9][0-9 ()-]{5,19}$"))&&value.count{it.isDigit()} in 7..15
internal fun loadPerson(c:Context)=runCatching{
    val o=JSONObject(personPrefs(c).getString("profile","{}")?:"{}")
    val street=o.optString("address");val phone=o.optString("phone")
    // Previous versions accidentally saved phone/address in reverse order. Recover obvious swaps.
    val swapped=validPhone(street)&&!validPhone(phone)
    Person(name=o.optString("name"),dob=o.optString("dob"),email=o.optString("email"),address=if(swapped)phone else street,phone=if(swapped)street else phone,notes=o.optString("notes"))
}.getOrDefault(Person())
internal fun savePerson(c:Context,p:Person){personPrefs(c).edit().putString("profile",JSONObject().put("name",p.name).put("dob",p.dob).put("email",p.email).put("address",p.address).put("phone",p.phone).put("notes",p.notes).toString()).apply()}
internal fun age(dob:String):Int?=runCatching{val d=LocalDate.parse(dob);val today=LocalDate.now();require(!d.isAfter(today)&&d.isAfter(today.minusYears(130)));Period.between(d,today).years}.getOrNull()
private val IncompleteOrange=Color(0xFFF18B27)
private val CompleteGreen=Color(0xFF27A56D)
internal fun firstInitial(name:String):String = name.trim().firstOrNull()?.toString()?.uppercase(java.util.Locale.getDefault()).orEmpty().take(3)
internal fun profileMissing(p:Person):List<String> = buildList{
    if(p.name.trim().isEmpty())add("name")
    if(age(p.dob)==null)add("date of birth")
    if(!android.util.Patterns.EMAIL_ADDRESS.matcher(p.email.trim()).matches())add("email")
    if(!validPhone(p.phone))add("phone")
    if(p.address.isBlank())add("address")
}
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
@Composable internal fun PersonPage(title:String,subtitle:String,back:(()->Unit)?=null,body:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=19.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(15.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            if(back!=null)IconButton(onClick=back){Text("‹",fontSize=34.sp)}
            Column(Modifier.weight(1f)){Text(title,fontSize=32.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp);Text(subtitle,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }
        body()
    }
}
@Composable internal fun PersonPanel(body:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth(),color=MaterialTheme.colorScheme.surface,shape=personalShape,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.6f))){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)}
}
@Composable internal fun PersonMuted(text:String){Text(text,fontSize=13.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
@Composable internal fun PersonButton(text:String,onClick:()->Unit,red:Boolean=false,enabled:Boolean=true){Button(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=49.dp),shape=RoundedCornerShape(14.dp),colors=if(red)ButtonDefaults.buttonColors(containerColor=PersonalRed,contentColor=Color.White)else ButtonDefaults.buttonColors()){Text(text,fontWeight=FontWeight.SemiBold)}}
@Composable internal fun PersonField(value:String,change:(String)->Unit,label:String,multi:Boolean=false){OutlinedTextField(value,change,Modifier.fillMaxWidth(),label={Text(label)},singleLine=!multi,minLines=if(multi)2 else 1,shape=RoundedCornerShape(13.dp))}

@Composable fun ProfileAvatar(c:RescueController,open:()->Unit){
    val photo=remember(c.profileRevision){readPhoto(c.activity,"avatar")}
    val person=remember(c.profileRevision){loadPerson(c.activity)}
    val initials=firstInitial(person.name)
    val complete=profileMissing(person).isEmpty()
    val ring=if(complete)CompleteGreen else IncompleteOrange
    IconButton(onClick=open,modifier=Modifier.size(48.dp)){
        Box(Modifier.size(44.dp).border(2.dp,ring,CircleShape).padding(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
            if(photo!=null)Image(photo.asImageBitmap(),if(complete)"Profile complete"else"Profile incomplete",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            else Text(initials.ifBlank{"A"},fontSize=if(initials.isBlank())14.sp else 16.sp,color=ring,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable fun PersonalProfile(c:RescueController,back:()->Unit)=PersonPage("Edit profile","Personal details",back){
    SecureRecordScreen(c)
    ProfileForm(c)
}
@Composable internal fun ProfileForm(c:RescueController,onSaved:(()->Unit)?=null){

    var saved by remember{mutableStateOf(loadPerson(c.activity))}
    var name by remember{mutableStateOf(saved.name)};var dob by remember{mutableStateOf(saved.dob)}
    var email by remember{mutableStateOf(saved.email)};var phone by remember{mutableStateOf(saved.phone)}
    var address by remember{mutableStateOf(saved.address)};var notes by remember{mutableStateOf(saved.notes)}
    var avatar by remember{mutableStateOf(readPhoto(c.activity,"avatar"))}
    var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val missing=profileMissing(saved)
    val draft=Person(name=name.trim(),dob=dob.trim(),email=email.trim(),address=address.trim(),phone=phone.trim(),notes=notes.trim())
    val unsaved=draft!=saved
    val complete=missing.isEmpty()&&!unsaved
    val completionColor=if(complete)CompleteGreen else IncompleteOrange
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)scope.launch{busy=true;val img=importPhoto(c.activity,uri,"avatar",900);if(img!=null){avatar=img;c.refreshProfile()} else c.toast("Could not import profile photo");busy=false}}
    PersonPanel {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            Box(Modifier.size(88.dp).border(3.dp,completionColor,CircleShape).padding(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
                avatar?.let{Image(it.asImageBitmap(),"Profile photo",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}?:Text(firstInitial(name).ifBlank{"A"},fontWeight=FontWeight.Bold,fontSize=36.sp)
            }
            Column(Modifier.weight(1f)){Text(name.ifBlank{"Your name"},fontSize=22.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis);PersonMuted(age(dob)?.let{"Age $it"}?:"Add your date of birth");TextButton(onClick={gallery.launch("image/*")},enabled=!busy){Text(if(avatar==null)"Add optional photo" else "Change photo")}}
            IconButton(onClick={c.toggleTheme()}){Text(if(c.dark)"☀" else "☾",fontSize=24.sp)}
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
            Text("●",color=completionColor,fontSize=12.sp)
            Text(if(complete)"Profile complete" else if(unsaved)"Unsaved changes"else"Profile incomplete",color=completionColor,fontWeight=FontWeight.Bold,fontSize=13.sp)
        }
        if(!complete&&missing.isNotEmpty())PersonMuted("Still needed: "+missing.joinToString(", "))
        if(avatar!=null)TextButton(onClick={photoFile(c.activity,"avatar").delete();avatar=null;c.refreshProfile()}){Text("Remove photo")}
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
        PersonButton(if(onSaved==null)"Save profile" else "Save & continue",{
            when{
                dob.isNotBlank()&&age(dob)==null->c.toast("Enter a valid birth date, e.g. 2006-06-15")
                email.isNotBlank()&&!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()->c.toast("Enter a valid email")
                phone.isNotBlank()&&!validPhone(phone)->c.toast("Enter a valid phone number")
                else->{val current=Person(name=name.trim().take(120),dob=dob.trim(),email=email.trim().take(180),address=address.trim().take(300),phone=phone.trim().take(40),notes=notes.trim().take(500));savePerson(c.activity,current);c.refreshProfile();saved=current;name=current.name;dob=current.dob;email=current.email;address=current.address;phone=current.phone;notes=current.notes;c.saveMedical(c.medical.copy(name=current.name));c.toast("Profile saved");onSaved?.invoke()}
            }
        })
        PersonMuted("Profile and photos are stored on this device only. Your address and email are not sent with SOS or to the AI service.")
    }

}

private val CardInk=Color(0xFF14191D)
private val CardMuted=Color(0xFF647078)
private val CardLine=Color(0xFFE3E7E9)
@Composable private fun HealthCardFace(person:Person,photo:Bitmap?,medical:Medical,numbers:IdentityNumbers,reveal:Boolean=false,shortcut:Boolean=false){
    Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Image(androidx.compose.ui.res.painterResource(R.drawable.rescuelink_logo),"AidNet",Modifier.size(31.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)){Text("AidNet.",fontSize=19.sp,color=CardInk,fontWeight=FontWeight.ExtraBold,letterSpacing=(-.7).sp);Text("PERSONAL HEALTH CARD",fontSize=9.sp,color=CardMuted,fontWeight=FontWeight.SemiBold,letterSpacing=.7.sp)}
            if(shortcut)Text("›",color=CardInk,fontSize=28.sp)else Surface(shape=RoundedCornerShape(9.dp),color=Color(0xFFFFE8E8)){Text("MEDICAL",Modifier.padding(horizontal=9.dp,vertical=5.dp),fontSize=9.sp,color=Color(0xFFB52437),fontWeight=FontWeight.Bold)}
        }
        HorizontalDivider(color=CardLine)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Box(Modifier.size(68.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFEFF1F2)),contentAlignment=Alignment.Center){
                if(photo!=null)Image(photo.asImageBitmap(),"Profile portrait",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
                else Text(firstInitial(person.name.ifBlank{medical.name}).ifBlank{"A"},color=CardInk,fontWeight=FontWeight.Bold,fontSize=29.sp)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(person.name.ifBlank{medical.name.ifBlank{"Your name"}},color=CardInk,fontWeight=FontWeight.Bold,fontSize=19.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(listOfNotNull(person.dob.takeIf{it.isNotBlank()},age(person.dob)?.let{"Age $it"}).joinToString(" · ").ifBlank{"Date of birth not added"},fontSize=11.sp,color=CardMuted)
                Text("Blood group  "+medical.blood.ifBlank{"—"},fontSize=12.sp,color=Color(0xFFB52437),fontWeight=FontWeight.Bold)
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){
            Column(Modifier.weight(1f)){Text("PHONE",fontSize=9.sp,color=CardMuted,fontWeight=FontWeight.SemiBold);Text(person.phone.ifBlank{"Not added"},fontSize=12.sp,color=CardInk,maxLines=2,overflow=TextOverflow.Ellipsis)}
            Column(Modifier.weight(1.4f)){Text("EMAIL",fontSize=9.sp,color=CardMuted,fontWeight=FontWeight.SemiBold);Text(person.email.ifBlank{"Not added"},fontSize=12.sp,color=CardInk,maxLines=2,overflow=TextOverflow.Ellipsis)}
        }
        HorizontalDivider(color=CardLine)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Column(Modifier.weight(1f)){Text("AADHAAR",fontSize=9.sp,color=CardMuted,fontWeight=FontWeight.SemiBold);Text(if(reveal)numbers.aadhaar.ifBlank{"Not added"}else maskNumber(numbers.aadhaar),fontSize=11.sp,color=CardInk,fontWeight=FontWeight.Medium,maxLines=2)}
            Column(Modifier.weight(1f)){Text("ABHA",fontSize=9.sp,color=CardMuted,fontWeight=FontWeight.SemiBold);Text(if(reveal)numbers.abha.ifBlank{"Not added"}else maskNumber(numbers.abha),fontSize=11.sp,color=CardInk,fontWeight=FontWeight.Medium,maxLines=2)}
        }
        Text(if(shortcut)"Tap to view your health card"else"Personal record · Not an official ID",fontSize=10.sp,color=CardMuted)
    }
}
@Composable internal fun PremiumCardShortcut(c:RescueController,open:()->Unit){
    val person=remember(c.profileRevision){loadPerson(c.activity)}
    val numbers=remember{getIdentityNumbers(c.activity)}
    val photo=remember(c.profileRevision){readPhoto(c.activity,"avatar")}
    Surface(onClick=open,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),color=Color.White,border=BorderStroke(1.dp,CardLine),shadowElevation=3.dp){
        HealthCardFace(person,photo,c.medical,numbers,shortcut=true)
    }
}

@Composable fun MedicalIdentityPage(c:RescueController,back:()->Unit,go:(String)->Unit)=PersonPage("Medical ID","Private health card",back){
    val person=remember(c.profileRevision){loadPerson(c.activity)}
    val health=remember{loadHealthDetails(c.activity)}
    val insurance=remember{readInsurance(c.activity)}
    val name=person.name.ifBlank{c.medical.name}
    val blood=c.medical.blood
    val allergies=c.medical.allergies
    val notes=c.medical.notes
    val medications=health.medications
    val conditionNotes=health.conditionNotes
    val draftHealth=health
    var avatar by remember{mutableStateOf(readPhoto(c.activity,"avatar"))}
    var faceBack by rememberSaveable{mutableStateOf(false)}
    var numbers by remember{mutableStateOf(getIdentityNumbers(c.activity))}
    var revealNumbers by remember{mutableStateOf(false)}
    var confirmReveal by remember{mutableStateOf(false)}
    SecureRecordScreen(c)
    val rotation by animateFloatAsState(targetValue=if(faceBack)180f else 0f,animationSpec=tween(480),label="health card flip")
    val actualBack=rotation>=90f
    Box(Modifier.fillMaxWidth().graphicsLayer{rotationY=rotation;cameraDistance=15*density}.clip(RoundedCornerShape(23.dp)).background(Color.White).border(1.dp,CardLine,RoundedCornerShape(23.dp)).clickable{faceBack=!faceBack}){
        Box(Modifier.fillMaxWidth().heightIn(min=280.dp).graphicsLayer{rotationY=if(actualBack)180f else 0f}){
            if(!actualBack)HealthCardFace(person,avatar,Medical(name,blood,allergies,notes),numbers,revealNumbers)
            else Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Text("Emergency information",color=CardInk,fontWeight=FontWeight.Bold,fontSize=21.sp)
                HorizontalDivider(color=CardLine)
                Text("Allergies: "+allergies.ifBlank{"Not entered"},color=CardInk,fontSize=13.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                Text("Conditions: "+conditionText(draftHealth).ifBlank{conditionNotes.ifBlank{"Not entered"}},color=CardInk,fontSize=13.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                Text("Medicines: "+medications.ifBlank{"Not entered"},color=CardInk,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(disabilityText(health).isNotBlank()||health.assistance.isNotBlank())Text("Accessibility: "+listOf(disabilityText(health),health.assistance).filter{it.isNotBlank()}.joinToString(" · "),color=CardMuted,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(insurance.provider.isNotBlank())Text("Insurance: "+insurance.provider,color=CardMuted,fontSize=12.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(c.contacts.firstOrNull()?.let{"Emergency contact: ${it.name} · ${it.phone}"}?:"No emergency contact saved",color=CardInk,fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=3,overflow=TextOverflow.Ellipsis)
                Text("Personal record · Not an official document",fontSize=10.sp,color=CardMuted)
            }
        }
    }
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        OutlinedButton(onClick={faceBack=!faceBack},modifier=Modifier.weight(1f)){Text(if(faceBack)"Show front" else "Flip card")}
        OutlinedButton(onClick={if(revealNumbers)revealNumbers=false else confirmReveal=true},modifier=Modifier.weight(1f),enabled=numbers.aadhaar.isNotBlank()||numbers.abha.isNotBlank()){Text(if(revealNumbers)"Hide numbers"else"Reveal numbers")}
    }
    if(confirmReveal)AlertDialog(onDismissRequest={confirmReveal=false},title={Text("Reveal private numbers?")},text={Text("Only show your own ID numbers to someone you trust. They are masked by default and stored only on this device.")},confirmButton={Button(onClick={confirmReveal=false;revealNumbers=true;faceBack=false}){Text("Reveal")}},dismissButton={TextButton(onClick={confirmReveal=false}){Text("Cancel")}})
    PersonPanel{
        Text("Your health records",fontWeight=FontWeight.Bold,fontSize=19.sp)
        RecordRow("Health details",if(blood.isBlank())"Allergies, blood group, conditions" else "Blood group $blood", "medical",{go("Health details")})
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
        RecordRow("Identity documents","Aadhaar & ABHA · private", "identity",{go("Identity documents")})
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
        RecordRow("Health insurance",insurance.provider.ifBlank{"Policy details and certificate"}, "insurance",{go("Health insurance")})
    }
    PersonMuted("Your personal health card is not an official identity, medical or insurance certificate.")
}
@Composable internal fun HealthDetailsPage(c:RescueController,back:()->Unit)=PersonPage("Health details","Personal medical information",back){
    SecureRecordScreen(c)
    HealthDetailsForm(c)
}
@Composable internal fun IdentityDocumentsPage(c:RescueController,back:()->Unit)=PersonPage("Identity documents","Aadhaar and ABHA",back){
    SecureRecordScreen(c)
    var numbers by remember{mutableStateOf(getIdentityNumbers(c.activity))}
    PrivateIdentityPanel(c,numbers,{numbers=it})
}
@Composable internal fun HealthDetailsForm(c:RescueController,onSaved:(()->Unit)?=null){
    val person=remember(c.profileRevision){loadPerson(c.activity)}
    val health=remember{loadHealthDetails(c.activity)}
    var conditionSelection by remember{mutableStateOf(health.conditions)}
    var disabilitySelection by remember{mutableStateOf(health.disabilities)}
    var conditionNotes by remember{mutableStateOf(health.conditionNotes)}
    var medications by remember{mutableStateOf(health.medications)}
    var care by remember{mutableStateOf(health.care)}
    var disabilityNotes by remember{mutableStateOf(health.disabilityNotes)}
    var assistance by remember{mutableStateOf(health.assistance)}
    var conditionsOpen by remember{mutableStateOf(false)}
    var accessibilityOpen by remember{mutableStateOf(false)}
    val name=person.name.ifBlank{c.medical.name}
    var blood by remember{mutableStateOf(c.medical.blood)}
    var allergies by remember{mutableStateOf(c.medical.allergies)}
    var notes by remember{mutableStateOf(c.medical.notes)}
    PersonPanel{
        Text("Medical information",fontWeight=FontWeight.Bold,fontSize=18.sp)
        PersonField(blood,{blood=it},"Blood group (if known)");PersonField(allergies,{allergies=it},"Allergies",true);PersonField(notes,{notes=it},"Medical notes",true)
        RecordRow("Known conditions","${conditionSelection.size} selected","medical",{conditionsOpen=!conditionsOpen})
        if(conditionsOpen){
            PersonMuted("Only select known conditions. Blank does not mean none.")
            HealthChoiceList(conditionOptions,conditionSelection,{conditionSelection=it})
        }
        PersonField(conditionNotes,{conditionNotes=it.take(500)},"Other conditions or details",true)
        PersonField(medications,{medications=it.take(500)},"Current medicines (optional)",true)
        PersonField(care,{care=it.take(500)},"Care instructions / preferences",true)
        HorizontalDivider()
        RecordRow("Disability & accessibility","${disabilitySelection.size} selected","medical",{accessibilityOpen=!accessibilityOpen})
        if(accessibilityOpen){
            HealthChoiceList(disabilityOptions,disabilitySelection,{disabilitySelection=it})
            PersonField(disabilityNotes,{disabilityNotes=it.take(500)},"Disability details",true)
            PersonField(assistance,{assistance=it.take(500)},"Assistance needs",true)
        }
        PersonButton(if(onSaved==null)"Save health details"else"Save & continue",{
            c.saveMedical(Medical(name.take(120),blood.take(40),allergies.take(500),notes.take(500)))
            val current=loadHealthDetails(c.activity)
            saveHealthDetails(c.activity,current.copy(conditions=conditionSelection,conditionNotes=conditionNotes,medications=medications,care=care,disabilities=disabilitySelection,disabilityNotes=disabilityNotes,assistance=assistance))
            c.toast("Health details saved");onSaved?.invoke()
        })
        PersonMuted("Editable private record, not a verified medical document. Card content is not shared through SOS or AI.")
    }
}

private fun date(ms:Long)=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(ms))
private fun timeSpan(ms:Long):String{val s=ms.coerceAtLeast(0)/1000;return if(s>=3600)"${s/3600}h ${s%3600/60}m" else "${s/60}m ${s%60}s"}
@Composable fun UsefulActivity(c:RescueController)=PersonPage("Activity","Health and safety"){
    WearableActivityPanel(c)
    Text("Emergency history",fontSize=22.sp,fontWeight=FontWeight.Bold)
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
        c.open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"AidNet incident summary\n$text"),"Share summary"))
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
