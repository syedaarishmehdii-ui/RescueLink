package com.rescuelink.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.*

private val Red=Color(0xFFEF253D)
private val Green=Color(0xFF28B77A)
private val corners=RoundedCornerShape(23.dp)
private val C: ColorScheme
    @Composable get() = MaterialTheme.colorScheme
private fun stamp(ms:Long)=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(ms))
private fun remaining(ms:Long):String { val sec=(ms.coerceAtLeast(0)+999)/1000; return "%02d:%02d".format(sec/60,sec%60) }

@Composable
fun RescueApp(c:RescueController, requestLocation:()->Unit, requestSms:()->Unit) {
    val scheme=if(c.dark) darkColorScheme(primary=Color.White,onPrimary=Color.Black,background=Color.Black,onBackground=Color.White,surface=Color(0xFF121212),onSurface=Color.White,surfaceVariant=Color(0xFF1C1C1E),onSurfaceVariant=Color(0xFFB4B4B8),outline=Color(0xFF333336),error=Red,secondary=Color(0xFFD2D2D2),secondaryContainer=Color(0xFF242424),onSecondaryContainer=Color.White)
    else lightColorScheme(primary=Color.Black,onPrimary=Color.White,background=Color.White,onBackground=Color.Black,surface=Color(0xFFF5F5F7),onSurface=Color.Black,surfaceVariant=Color(0xFFEEEEF0),onSurfaceVariant=Color(0xFF626268),outline=Color(0xFFDADADD),error=Red,secondary=Color(0xFF46464A),secondaryContainer=Color(0xFFE9E9EB),onSecondaryContainer=Color.Black)
    var page by rememberSaveable { mutableStateOf("Home") }; var filter by rememberSaveable { mutableStateOf("all") }
    var confirmSOS by remember { mutableStateOf(false) }
    val tabs=listOf("Home","Explore","Safety","Activity","Profile")
    fun go(p:String) { page=p }
    BackHandler(page!="Home") { page="Home" }
    SideEffect {
        val window=c.activity.window
        androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
            isAppearanceLightStatusBars=!c.dark; isAppearanceLightNavigationBars=!c.dark
        }
    }
    MaterialTheme(colorScheme=scheme) {
        Scaffold(containerColor=C.background,bottomBar={
            Surface(color=C.background,shadowElevation=0.dp) {
                Column { HorizontalDivider(color=C.outline.copy(alpha=.6f))
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=5.dp,vertical=7.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
                        tabs.forEach { tab ->
                            val selected=page==tab || (tab=="Safety" && page in listOf("Contacts","Medical ID","Journey","Toolkit","RescueAI")) || (tab=="Explore" && page in listOf("Downloads","World atlas")) || (tab=="Profile" && page=="Settings") || (tab=="Home" && page=="Live location")
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { if(tab=="Explore") filter="all"; go(tab) }.padding(vertical=5.dp), horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(44.dp,31.dp).clip(RoundedCornerShape(15.dp)).background(if(selected) C.surfaceVariant else Color.Transparent),contentAlignment=Alignment.Center) { Glyph(tab, if(selected) C.onBackground else C.onSurfaceVariant,21) }
                                Text(tab,fontSize=10.sp,fontWeight=if(selected) FontWeight.Bold else FontWeight.Medium,color=if(selected) C.onBackground else C.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }) { pad ->
            Crossfade(targetState=page,modifier=Modifier.fillMaxSize().padding(pad),label="page") { current ->
                when(current) {
                    "Home" -> Home(c,requestLocation,{confirmSOS=true},::go,{ filter=it; go("Explore") })
                    "Explore" -> Explore(c,filter,{filter=it},requestLocation,{go("Downloads")},{go("World atlas")})
                    "Downloads" -> Downloads(c,{go("Explore")})
                    "World atlas" -> WorldAtlas(c,{go("Explore")},{filter="all";go("Explore")})
                    "RescueAI" -> RescueAid(c,{go("Home")},{filter="hospital";go("Explore")})
                    "Live location" -> LiveLocationPage(c,{go("Home")},requestLocation,{filter="all";go("Explore")})
                    "Safety" -> Safety(c,::go,requestSms)
                    "Contacts" -> Contacts(c,{go("Safety")},requestSms)
                    "Medical ID" -> MedicalIdentityPage(c,{go("Safety")})
                    "Journey" -> Journey(c,{go("Safety")})
                    "Toolkit" -> Toolkit(c,{go("Safety")})
                    "Activity" -> UsefulActivity(c,{go("RescueAI")})
                    "Profile" -> PersonalProfile(c,{go("Settings")})
                    else -> Profile(c,requestLocation,requestSms)
                }
            }
        }
        if(confirmSOS) AlertDialog(onDismissRequest={confirmSOS=false},title={Text("Activate SOS?")},text={Text("This records an emergency. "+if(c.autoSms) "REAL SMS will be submitted to ${c.contacts.size} trusted contact(s)." else "Automatic SMS is off. You can send a message manually.")},confirmButton={Button(onClick={confirmSOS=false;c.startSOS()},colors=ButtonDefaults.buttonColors(containerColor=Red,contentColor=Color.White)){Text("Activate SOS")}},dismissButton={TextButton(onClick={confirmSOS=false}){Text("Cancel")}})
        if(c.timerNotice) AlertDialog(onDismissRequest={c.dismissTimer()},title={Text("Safety check-in due")},text={Text("Are you safe? No message has been sent. Activate SOS if you need assistance.")},confirmButton={Button(onClick={c.dismissTimer();confirmSOS=true}){Text("SOS")}},dismissButton={TextButton(onClick={c.dismissTimer()}){Text("I'm safe")}})
    }
}

@Composable private fun Page(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=19.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(15.dp),content=content)
}
@Composable private fun Header(title:String, subtitle:String?=null, back:(()->Unit)?=null, action:@Composable (() -> Unit)?=null) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        if(back!=null) IconButton(onClick=back) { Text("‹",fontSize=36.sp) }
        Column(Modifier.weight(1f)) {
            Text(title,fontSize=32.sp,letterSpacing=(-1.2).sp,fontWeight=FontWeight.Bold,color=C.onBackground)
            if(subtitle!=null) Text(subtitle,color=C.onSurfaceVariant,fontSize=13.sp)
        }
        action?.invoke()
    }
}
@Composable private fun Panel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    Surface(modifier=modifier.fillMaxWidth(),shape=corners,color=C.surface,border=BorderStroke(1.dp,C.outline.copy(alpha=.6f))) {
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}
@Composable private fun Muted(s:String) { Text(s,fontSize=13.sp,color=C.onSurfaceVariant,lineHeight=18.sp) }
@Composable private fun Section(s:String) { Text(s,fontWeight=FontWeight.SemiBold,fontSize=21.sp,letterSpacing=(-.4).sp) }
@Composable private fun Pill(label:String, healthy:Boolean=false) { Surface(color=C.surfaceVariant,shape=CircleShape) { Row(Modifier.padding(horizontal=11.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) { Box(Modifier.size(7.dp).background(if(healthy) Green else C.onSurfaceVariant,CircleShape)); Text(label,fontSize=11.sp,fontWeight=FontWeight.Medium) } } }
@Composable private fun Action(label:String,icon:String,detail:String,click:()->Unit,modifier:Modifier=Modifier) {
    Surface(onClick=click,modifier=modifier,shape=corners,color=C.surface,border=BorderStroke(1.dp,C.outline.copy(alpha=.65f))) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(38.dp).background(C.surfaceVariant,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Glyph(icon,C.onSurface,21)}
            Text(label,fontSize=15.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(detail.isNotEmpty()) Text(detail,fontSize=11.sp,color=C.onSurfaceVariant,maxLines=2)
        }
    }
}
@Composable private fun FullAction(label:String,click:()->Unit,red:Boolean=false,enabled:Boolean=true) {
    Button(onClick=click,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=49.dp),shape=RoundedCornerShape(15.dp),colors=if(red) ButtonDefaults.buttonColors(containerColor=Red,contentColor=Color.White) else ButtonDefaults.buttonColors()) { Text(label,fontWeight=FontWeight.SemiBold) }
}
@Composable private fun Field(value:String,change:(String)->Unit,label:String,modifier:Modifier=Modifier) {
    OutlinedTextField(value,change,modifier.fillMaxWidth(),label={Text(label)},singleLine=true,shape=RoundedCornerShape(14.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun HeroSOS(active:Boolean,onPress:()->Unit) {
    val tr=rememberInfiniteTransition(label="radar")
    val phase by tr.animateFloat(0f,1f,infiniteRepeatable(tween(2800,easing=LinearEasing),RepeatMode.Restart),label="pulse")
    val haptic=LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth().height(250.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.size(248.dp)) {
            val r=size.minDimension/2
            drawCircle(Brush.radialGradient(listOf(Red.copy(alpha=.19f),Color.Transparent),radius=r),radius=r)
            for(i in 0..2) { val p=(phase+i/3f)%1f; drawCircle(Red.copy(alpha=(1-p)*.5f),r*(.76f+.23f*p),style=Stroke(1.5.dp.toPx())) }
            for(i in 0..59) { val a=i*PI/30; val inner=r*(if(i%5==0) .94f else .97f); drawLine(Red.copy(alpha=if(i%5==0) .45f else .18f),Offset(center.x+(cos(a)*inner).toFloat(),center.y+(sin(a)*inner).toFloat()),Offset(center.x+(cos(a)*r).toFloat(),center.y+(sin(a)*r).toFloat()),1.dp.toPx()) }
        }
        Box(Modifier.size(181.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFF5C62),Red,Color(0xFFAF001B)))).border(2.dp,Color(0xFFFF929A).copy(alpha=.7f),CircleShape)
            .combinedClickable(onClick={if(!active){haptic.performHapticFeedback(HapticFeedbackType.LongPress);onPress()}},onLongClick={if(!active){haptic.performHapticFeedback(HapticFeedbackType.LongPress);onPress()}}),contentAlignment=Alignment.Center) {
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Glyph("Safety",Color.White,33)
                Text(if(active) "SOS" else "SOS",fontSize=49.sp,fontWeight=FontWeight.Black,color=Color.White,letterSpacing=(-2).sp)
                Text(if(active) "ACTIVE" else "PRESS FOR HELP",fontWeight=FontWeight.SemiBold,fontSize=9.sp,letterSpacing=1.3.sp,color=Color.White)
            }
        }
    }
}

@Composable private fun Home(c:RescueController,requestLocation:()->Unit,onSOS:()->Unit,go:(String)->Unit,find:(String)->Unit) = Page {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Image(painterResource(R.drawable.rescuelink_logo),"RescueLink logo",Modifier.size(42.dp))
        Spacer(Modifier.width(10.dp)); Text("RescueLink",fontSize=23.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.8).sp,modifier=Modifier.weight(1f))
        ProfileAvatar(c,{go("Profile")})
    }
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Text(if(c.active!=null) "Emergency active" else "Your safety, first.",fontSize=35.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1.5).sp,lineHeight=39.sp)
        Muted(if(c.active!=null) "Stay where it is safe and contact someone you trust." else "Emergency tools and offline assistance.")
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Pill(if(c.fix==null) "GPS pending" else if(c.now-c.fix!!.time>120000) "Last GPS" else "GPS ready",c.fix?.let { c.now-it.time<120000 }==true)
        Pill(if(c.online) "Online" else "Offline",c.online)
        Pill(if(c.battery>=0) "${c.battery}%" else "Battery —")
    }
    HeroSOS(c.active!=null,onSOS)
    if(c.active!=null) Panel {
        Text("SOS is active",color=Red,fontWeight=FontWeight.Bold)
        Muted(c.smsStatus); Muted(c.syncState)
        FullAction("I'm safe · end SOS",c::safe)
        FullAction("Dial 112 · India",{c.dial()},red=true)
        Text("Call trusted contacts",fontWeight=FontWeight.SemiBold)
        if(c.contacts.isEmpty())Muted("No trusted contacts saved.")
        c.contacts.forEach{t->Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(t.name,fontWeight=FontWeight.SemiBold);Muted(t.phone)};OutlinedButton(onClick={c.dial(t.phone)}){Text("Call")}}}
        var confirmSend by remember { mutableStateOf(false) }
        if(c.contacts.isNotEmpty())OutlinedButton(onClick={confirmSend=true},modifier=Modifier.fillMaxWidth()){Text("Send / retry SOS SMS to all")}
        if(confirmSend)AlertDialog(onDismissRequest={confirmSend=false},title={Text("Send real SMS to all?")},text={Text("This can send duplicate messages and may incur carrier fees. SMS delivery is not verified.")},confirmButton={Button(onClick={confirmSend=false;if(c.hasSmsPermission())c.sendEmergencySms()else go("Contacts")}){Text("Send")}},dismissButton={TextButton(onClick={confirmSend=false}){Text("Cancel")}})
        OutlinedButton(onClick={go("Contacts")},modifier=Modifier.fillMaxWidth()){Text("Message or manage contacts")}
    } else {
        Muted("SOS opens a confirmation. No message is sent until you activate it.")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick={c.dial()},modifier=Modifier.weight(1f)){Text("Dial 112")}; OutlinedButton(onClick={go("Contacts")},modifier=Modifier.weight(1f)){Text("Contacts")} }
    }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) { Glyph("Explore",C.onSurface,24); Spacer(Modifier.width(8.dp)); Text("Live location",fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f)); TextButton(onClick=requestLocation){Text("Enable GPS")} }
        c.fix?.let { f->Text("%.5f, %.5f".format(f.lat,f.lon),fontWeight=FontWeight.Medium); Muted("±${f.accuracy.toInt()} m · ${stamp(f.time)}") } ?: Muted(c.gpsStatus)
        FullAction("Live GPS and journey tracking",{go("Live location")})
    
    }
    Section("Assistance")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Action("RescueAI","hospital","First-aid guide and photo help",{go("RescueAI")},Modifier.weight(1f))
        Action("World atlas","Explore","Offline world and city search",{go("World atlas")},Modifier.weight(1f))
    }
    FullAction("Connect smartwatch · health readings",{go("Activity")})
    FullAction("Offline maps and nearby places",{go("Explore")})
    Section("Nearby places")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Action("Hospitals","hospital","",{find("hospital")},Modifier.weight(1f));Action("Police","Safety","",{find("police")},Modifier.weight(1f)) }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Action("Petrol pumps","fuel","",{find("fuel")},Modifier.weight(1f));Action("Cafés","cafe","",{find("cafe")},Modifier.weight(1f)) }
    Section("Safety toolkit")
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Action("Trusted circle","Contacts","Emergency contacts",{go("Contacts")},Modifier.weight(1f));Action("Journey guardian","Journey","Safety timer",{go("Journey")},Modifier.weight(1f))}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Action("Medical ID","hospital","Health information",{go("Medical ID")},Modifier.weight(1f));Action("Survival toolkit","Toolkit","Siren, torch, compass",{go("Toolkit")},Modifier.weight(1f))}
}

@Composable private fun Safety(c:RescueController,go:(String)->Unit,requestSms:()->Unit)=Page {
    Header("Safety","Your emergency tools")
    Panel { Text("Emergency contacts",fontWeight=FontWeight.Bold); Muted("${c.contacts.size} trusted contact(s) saved on this device.");FullAction("Manage trusted circle",{go("Contacts")}) }
    Panel { Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Shake to SOS",fontWeight=FontWeight.SemiBold);Muted("Two strong shakes within two seconds. Only while app is open.")};Switch(c.shakeArmed,{c.armShake(it)})}; Muted("If automatic SMS is armed, shake activation can send real messages.") }
    SmsPanel(c,requestSms)
    Action("RescueAI","hospital","Offline first aid and optional photo assistance",{go("RescueAI")},Modifier.fillMaxWidth())
    Action("Wearables","Activity","Bluetooth health readings",{go("Activity")},Modifier.fillMaxWidth())
    Action("Journey guardian","Journey","Set a local safety check-in timer",{go("Journey")},Modifier.fillMaxWidth())
    Action("Medical ID","hospital","Save blood group and important medical notes",{go("Medical ID")},Modifier.fillMaxWidth())
    Action("Survival toolkit","Toolkit","Siren, flashlight and compass",{go("Toolkit")},Modifier.fillMaxWidth())
    FullAction("Open emergency dialer · 112",{c.dial()},red=true)
}

@Composable private fun SmsPanel(c:RescueController,requestSms:()->Unit) {
    var ask by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Automatic emergency SMS",fontWeight=FontWeight.Bold);Muted("Off by default. Real messages and carrier fees may apply.")};Switch(c.autoSms,{if(it)ask=true else c.updateAutoSms(false)})}
        Muted(c.smsStatus); Muted("Requires a supported phone, SIM, signal and SMS permission. Delivery is not verified.")
    }
    if(ask) AlertDialog(onDismissRequest={ask=false},title={Text("Arm real SMS?")},text={Text("Activating SOS (including shake SOS) will submit a real message to every saved contact. Only use numbers you have permission to message. This setting stays armed until you turn it off. New contacts will also receive future SOS SMS.")},confirmButton={Button(onClick={ask=false;if(c.contacts.isEmpty())c.toast("Add emergency contacts first") else if(c.hasSmsPermission())c.updateAutoSms(true) else requestSms()}){Text("Arm SMS")}},dismissButton={TextButton(onClick={ask=false}){Text("Cancel")}})
}
@Composable private fun Contacts(c:RescueController,back:()->Unit,requestSms:()->Unit)=Page {
    Header("Trusted circle","Emergency contacts",back)
    var name by rememberSaveable { mutableStateOf("") }; var phone by rememberSaveable { mutableStateOf("") }
    Panel { Field(name,{name=it},"Contact name"); Field(phone,{phone=it},"Phone including country code"); FullAction("Add emergency contact",{if(c.addContact(name,phone)){name="";phone=""}else c.toast("Enter a valid name and phone number")}) }
    if(c.contacts.isEmpty()) Panel{Muted("No emergency contacts yet. Add someone who has agreed to help.")}
    c.contacts.forEachIndexed { i,t -> Panel {
        Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(42.dp).background(C.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Text(t.name.take(1).uppercase(),fontWeight=FontWeight.Bold)};Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(t.name,fontWeight=FontWeight.Bold);Muted(t.phone)};TextButton(onClick={c.removeContact(i)}){Text("Remove")}}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={c.dial(t.phone)},modifier=Modifier.weight(1f)){Text("Call")};Button(onClick={c.message(t)},modifier=Modifier.weight(1f)){Text("Message")}}
    } }
    SmsPanel(c,requestSms)
    Panel { Text("Message preview",fontWeight=FontWeight.Bold); Muted("SOS! I need urgent help. Please call me now. [Last GPS link and time, if available.]") }
}
@Composable private fun MedicalPage(c:RescueController,back:()->Unit)=Page {
    Header("Medical ID","Stored on this device",back)
    var name by rememberSaveable { mutableStateOf(c.medical.name) };var blood by rememberSaveable { mutableStateOf(c.medical.blood) };var allergies by rememberSaveable { mutableStateOf(c.medical.allergies) };var notes by rememberSaveable { mutableStateOf(c.medical.notes) }
    Panel { Field(name,{name=it},"Name");Field(blood,{blood=it},"Blood group");Field(allergies,{allergies=it},"Allergies");OutlinedTextField(notes,{notes=it},Modifier.fillMaxWidth(),label={Text("Medical notes")},minLines=3,shape=RoundedCornerShape(14.dp));FullAction("Save medical ID",{c.saveMedical(Medical(name,blood,allergies,notes));c.toast("Medical ID saved")}) }
    Muted("Private app storage, not a certified medical record. Not shared with the demo dashboard.")
}
@Composable private fun Journey(c:RescueController,back:()->Unit)=Page {
    Header("Journey guardian","Safety check-in",back)
    var minutes by rememberSaveable { mutableStateOf("15") }
    Panel { Text(if(c.timerEnd>0) remaining(c.timerEnd-c.now) else "Ready",fontSize=45.sp,fontWeight=FontWeight.Bold);Muted("Set a timer. When it expires while RescueLink is open, a local check-in appears. It does not automatically dispatch assistance or message contacts.");Field(minutes,{minutes=it},"Minutes (1–120)");FullAction("Start check-in timer",{val n=minutes.toIntOrNull();if(n!=null&&n in 1..120)c.startTimer(n)else c.toast("Enter 1–120 minutes")});OutlinedButton(onClick=c::cancelTimer,modifier=Modifier.fillMaxWidth()){Text("Cancel timer / I am safe")} }
}
@Composable private fun Toolkit(c:RescueController,back:()->Unit)=Page {
    Header("Survival toolkit","Works without data connection",back)
    Panel { Text("Compass",fontWeight=FontWeight.Bold);Text(if(c.compassAvailable)"${c.compass.roundToInt()}° magnetic" else "Sensor unavailable",fontSize=34.sp,fontWeight=FontWeight.Bold);Muted("Magnetic heading is approximate. Calibrate your phone and keep away from metal.") }
    Panel { Text("Emergency siren",fontWeight=FontWeight.Bold);FullAction(if(c.siren)"Stop siren" else "Play siren",c::toggleSiren,red=c.siren);Muted("Uses phone alarm audio while app is open.") }
    Panel { Text("Flashlight",fontWeight=FontWeight.Bold);FullAction(if(c.torch)"Turn off" else "Turn on",c::toggleTorch);Muted("Requires supported hardware.") }
}
@Composable private fun History(c:RescueController)=Page {
    Header("Activity","Local emergency history")
    if(c.incidents.isEmpty())Panel{Muted("No emergency incidents recorded.")}
    c.incidents.forEach { incident -> Panel { Row(verticalAlignment=Alignment.CenterVertically){Text(incident.kind,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text(if(incident.ended==0L)"ACTIVE" else "RESOLVED",color=if(incident.ended==0L)Red else Green,fontSize=11.sp,fontWeight=FontWeight.Bold)};Muted("Started ${stamp(incident.time)}");if(incident.ended>0)Muted("Ended ${stamp(incident.ended)}") } }
    if(c.incidents.any{it.ended>0}) { var confirm by remember { mutableStateOf(false) }; OutlinedButton(onClick={confirm=true},modifier=Modifier.fillMaxWidth()){Text("Clear resolved history")};if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Clear history?")},text={Text("Resolved local incidents will be deleted.")},confirmButton={Button(onClick={c.clearResolved();confirm=false}){Text("Delete")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}}) }
}
@Composable private fun Profile(c:RescueController,requestLocation:()->Unit,requestSms:()->Unit)=Page {
    Header("Settings","Personalize RescueLink")
    Panel { Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Dark appearance",fontWeight=FontWeight.Bold);Muted("Pure black mode")};Switch(c.dark,{c.toggleTheme()})} }
    Panel { Text("Location permission",fontWeight=FontWeight.Bold);Muted(c.gpsStatus);FullAction("Request location permission",requestLocation) }
    SmsPanel(c,requestSms)
    var token by rememberSaveable { mutableStateOf(c.demoToken) }
    var usb by rememberSaveable{mutableStateOf(c.dashboardUsb)}
    Panel {
        Text("Local web command center",fontWeight=FontWeight.Bold)
        Muted("Start the local dashboard on your laptop. Enable only for your private demo. This shares incident status and last GPS while the app is open; no medical records or wearable readings are sent.")
        Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=usb,onCheckedChange={usb=it},enabled=!c.demoEnabled);Text("Physical phone via USB (adb reverse)")}
        OutlinedTextField(token,{token=it},modifier=Modifier.fillMaxWidth(),label={Text("Dashboard token")},singleLine=true,visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation(),enabled=!c.demoEnabled)
        FullAction(if(c.demoEnabled)"Disable dashboard" else "Connect local dashboard",{c.configureDashboard(token,!c.demoEnabled,usb)})
        Muted(c.syncState)
        if(usb)OutlinedButton(onClick={c.open(Intent(Intent.ACTION_VIEW,Uri.parse("http://127.0.0.1:8765/")))},modifier=Modifier.fillMaxWidth()){Text("Open command center in phone browser")}
    }
    Panel { Text("About RescueLink",fontWeight=FontWeight.Bold);Muted("Version 3.1 · college project. No login required. This is not a monitored emergency dispatch service. Keep a way to contact emergency services independently.") }
}

@Composable private fun Downloads(c:RescueController,back:()->Unit)=Page {
    Header("Offline maps","Download a small region before travelling",back)
    var name by rememberSaveable { mutableStateOf("Hyderabad") };var lat by rememberSaveable { mutableStateOf("17.3850") };var lon by rememberSaveable { mutableStateOf("78.4867") };var radius by rememberSaveable { mutableStateOf("1000") }
    val scope=rememberCoroutineScope()
    Panel {
        Text("Select download area",fontWeight=FontWeight.Bold)
        Muted("The default is a sample central Hyderabad area. Choose your current GPS or enter coordinates for another area. Internet is required once to download.")
        OutlinedButton(onClick={c.fix?.let{lat=it.lat.toString();lon=it.lon.toString();name="My area"}?:c.toast("Enable GPS on Home first")},modifier=Modifier.fillMaxWidth()){Text("Use last GPS position")}
        Field(name,{name=it},"Region name");Field(lat,{lat=it},"Latitude");Field(lon,{lon=it},"Longitude");Field(radius,{radius=it},"Radius in metres (500–1500)")
        FullAction(if(c.maps.busy)"Downloading…" else "Download roads + nearby places",{
            val a=lat.toDoubleOrNull();val b=lon.toDoubleOrNull();val r=radius.toIntOrNull()
            if(a==null||b==null||r==null)c.toast("Enter valid coordinates and radius")
            else scope.launch { c.maps.download(name,Point(a,b),r) }
        },enabled=!c.maps.busy)
        if(c.maps.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(c.maps.status.isNotBlank()) Muted(c.maps.status)
        Muted("Coordinates are sent to the public Overpass map API when you start a download. Avoid downloading sensitive locations.")
    }
    Section("Saved regions")
    if(c.maps.regions.isEmpty()) Panel { Muted("Nothing saved yet.") }
    c.maps.regions.forEach { r -> Panel {
        Text(r.name,fontWeight=FontWeight.Bold);Muted("${r.roads.size} roads · ${r.places.size} places · ${"%.2f".format(r.bytes/1048576.0)} MB");Muted("Downloaded ${stamp(r.time)}")
        OfflineCanvas(r,c.fix,null,c.dark,135)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick=back,modifier=Modifier.weight(1f)){Text("Explore")};OutlinedButton(onClick={c.maps.delete(r)},modifier=Modifier.weight(1f),enabled=!c.maps.busy){Text("Delete")}}
    } }
    TextButton(onClick={c.open(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright")))}){Text("© OpenStreetMap contributors · ODbL")}
}
@Composable private fun Explore(c:RescueController,filter:String,setFilter:(String)->Unit,requestLocation:()->Unit,downloads:()->Unit,world:()->Unit)=Page {
    Header("Offline maps","Search any downloaded area",action={TextButton(onClick=downloads){Text("Downloads")}})
    FullAction("Open preinstalled world atlas",world)
    var useGps by rememberSaveable { mutableStateOf(false) }
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        FilterChip(selected=!useGps,onClick={useGps=false},label={Text("Region centre")})
        FilterChip(selected=useGps,onClick={useGps=true},label={Text("Last GPS")})
    }
    val regions=c.maps.regions
    var regionId by rememberSaveable { mutableStateOf("") }
    val r=regions.firstOrNull{it.id==regionId} ?: regions.firstOrNull()
    var search by rememberSaveable { mutableStateOf("") }
    var selected by remember(r?.id,filter) { mutableStateOf<Place?>(null) }
    if(r==null){Panel{Text("Download your first map",fontWeight=FontWeight.Bold);Muted("Map and place search work offline once you have saved a region.");FullAction("Download a region",downloads)}}
    else {
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { regions.forEach{region->FilterChip(selected=r.id==region.id,onClick={regionId=region.id},label={Text(region.name)})} }
        Panel {
            Text(r.name,fontWeight=FontWeight.Bold)
            OfflineCanvas(r,if(useGps)c.fix else null,selected,c.dark,265)
            Muted("Pinch to zoom · drag to pan. Red dot: last GPS when inside map. White/black dot: selected place.")
            TextButton(onClick={c.open(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/copyright")))}){Text("© OpenStreetMap contributors · ODbL",fontSize=11.sp)}
            val f=if(useGps)c.fix else null
            if(f==null) { Muted("Distances below are from the selected region centre. Search independently of your location.");if(useGps)TextButton(onClick=requestLocation){Text("Enable GPS")} }
            else { Muted("GPS: ${stamp(f.time)} · ±${f.accuracy.toInt()} m. Distances are straight-line, not driving distances.") }
        }
        Field(search,{search=it},"Search downloaded places")
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            FilterChip(selected=filter=="all",onClick={setFilter("all")},label={Text("All")})
            categories.forEach{(key,label)->FilterChip(selected=filter==key,onClick={setFilter(key)},label={Text(label)})}
        }
        val origin=if(useGps)c.fix?.let{Point(it.lat,it.lon)} ?: r.center else r.center
        val places=remember(r.id,filter,search,origin) { r.places.filter{(filter=="all"||it.category==filter)&&it.name.contains(search,true)}.sortedBy{meters(origin,it.point)} }
        selected?.let { p -> Panel {
            Text(p.name,fontWeight=FontWeight.Bold,fontSize=19.sp);Muted("${distanceLabel(meters(origin,p.point))} · Bearing ${bearing(origin,p.point)}° from ${if(!useGps||c.fix==null)"region centre" else "last GPS"}")
            Muted("Straight-line direction only. Follow safe, accessible roads; not turn-by-turn navigation.")
            FullAction("Open in installed map app",{c.open(Intent(Intent.ACTION_VIEW,Uri.parse("geo:${p.point.lat},${p.point.lon}?q=${p.point.lat},${p.point.lon}")) )})
            OutlinedButton(onClick={selected=null},modifier=Modifier.fillMaxWidth()){Text("Clear selection")}
        } }
        Section("Nearby results · ${places.size}")
        if(places.isEmpty()) Panel{Muted("No matching places in this saved region. This does not mean none exist in the real world.")}
        places.take(40).forEach{p->Surface(onClick={selected=p},shape=RoundedCornerShape(17.dp),color=C.surface,modifier=Modifier.fillMaxWidth()) {
            Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(37.dp).background(C.surfaceVariant,RoundedCornerShape(11.dp)),contentAlignment=Alignment.Center){Glyph(p.category,C.onSurface,19)}
                Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis);Muted(categories[p.category]?:p.category)}
                Text(distanceLabel(meters(origin,p.point)),fontWeight=FontWeight.SemiBold,fontSize=12.sp);Text("›",fontSize=23.sp)
            }
        }}
        if(places.size>40) Muted("Showing the nearest 40. Narrow your search for more specific results.")
        Muted("Offline data downloaded ${stamp(r.time)}. Availability and opening hours may be outdated.")
    }
}

@Composable private fun OfflineCanvas(region:Region,fix:Fix?,selected:Place?,dark:Boolean,height:Int) {
    var zoom by remember(region.id) { mutableFloatStateOf(1f) }
    var pan by remember(region.id) { mutableStateOf(Offset.Zero) }
    val surface=if(dark)Color(0xFF080808) else Color(0xFFECEFF0)
    val road=if(dark)Color(0xFF444448) else Color(0xFFACB1B5)
    val main=if(dark)Color(0xFF717176) else Color(0xFF73777C)
    val marker=if(dark)Color.White else Color.Black
    Box(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(17.dp)).background(surface)) {
        Canvas(Modifier.fillMaxSize().pointerInput(region.id){detectTransformGestures{_,delta,factor,_->zoom=(zoom*factor).coerceIn(.7f,8f);pan+=delta}}) {
            val scale=(size.minDimension/2/region.radius)*zoom
            fun project(p:Point):Offset {
                val x=(p.lon-region.center.lon)*111195*cos(Math.toRadians(region.center.lat))
                val y=(p.lat-region.center.lat)*111195
                return Offset(center.x+pan.x+x.toFloat()*scale,center.y+pan.y-y.toFloat()*scale)
            }
            clipRect {
                for(i in 0..8){val x=size.width*i/8;val y=size.height*i/8;drawLine(road.copy(alpha=.18f),Offset(x,0f),Offset(x,size.height));drawLine(road.copy(alpha=.18f),Offset(0f,y),Offset(size.width,y))}
                region.roads.forEach{r-> if(r.points.size>1) {
                    val path=Path();val a=project(r.points.first());path.moveTo(a.x,a.y)
                    r.points.drop(1).forEach{p->val v=project(p);path.lineTo(v.x,v.y)}
                    val major=r.type in listOf("motorway","trunk","primary","secondary","tertiary")
                    drawPath(path,if(major)main else road,style=Stroke(width=if(major)2.7.dp.toPx() else 1.15.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
                } }
                region.places.forEach{p->val pt=project(p.point);if(pt.x in 0f..size.width&&pt.y in 0f..size.height)drawCircle(main.copy(alpha=.85f),2.5.dp.toPx(),pt)}
                fix?.let { f -> val p=project(Point(f.lat,f.lon));if(p.x in 0f..size.width&&p.y in 0f..size.height){drawCircle(Red.copy(alpha=.24f),11.dp.toPx(),p);drawCircle(Red,5.dp.toPx(),p)} }
                selected?.let { p -> val pt=project(p.point);drawCircle(marker,7.dp.toPx(),pt);drawCircle(Red,3.dp.toPx(),pt) }
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(7.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            listOf("+" to {zoom=(zoom*1.4f).coerceAtMost(8f)},"−" to {zoom=(zoom/1.4f).coerceAtLeast(.7f)},"↺" to {zoom=1f;pan=Offset.Zero}).forEach { (label,action) -> Surface(onClick=action,shape=RoundedCornerShape(9.dp),color=surface,border=BorderStroke(1.dp,road)) { Box(Modifier.size(32.dp),contentAlignment=Alignment.Center){Text(label,fontSize=20.sp,color=marker)} } }
        }
        Surface(Modifier.align(Alignment.BottomStart).padding(5.dp),color=surface.copy(alpha=.94f),shape=RoundedCornerShape(4.dp)) { Text("© OpenStreetMap contributors",Modifier.padding(4.dp),fontSize=9.sp,color=marker) }
    }
}

@Composable private fun Glyph(name:String,color:Color,dim:Int) {
    Canvas(Modifier.size(dim.dp)) {
        val u=size.minDimension/24f
        fun p(x:Float,y:Float)=Offset(x*u,y*u)
        val sw=1.8f*u
        fun l(x:Float,y:Float,X:Float,Y:Float)=drawLine(color,p(x,y),p(X,Y),sw,StrokeCap.Round)
        fun circle(x:Float,y:Float,r:Float)=drawCircle(color,r*u,p(x,y),style=Stroke(sw))
        fun poly(vararg coords:Float) {
            val path=Path();path.moveTo(coords[0]*u,coords[1]*u);for(i in 2 until coords.size step 2)path.lineTo(coords[i]*u,coords[i+1]*u);drawPath(path,color,style=Stroke(sw,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        when(name) {
            "Home" -> {poly(3f,11f,12f,3f,21f,11f);poly(6f,10f,6f,21f,10f,21f,10f,15f,14f,15f,14f,21f,18f,21f,18f,10f)}
            "Explore","Journey" -> {circle(12f,12f,9f);poly(16f,7f,13f,13f,8f,17f,11f,11f,16f,7f)}
            "Safety","police","fire_station" -> {poly(12f,2f,21f,6f,20f,14f,17f,19f,12f,22f,7f,19f,4f,14f,3f,6f,12f,2f);poly(8f,12f,11f,15f,16f,9f)}
            "Activity" -> {poly(2f,12f,6f,12f,9f,5f,13f,19f,16f,12f,22f,12f)}
            "Profile","Contacts" -> {circle(12f,7f,4f);poly(4f,21f,4f,17f,7f,14f,17f,14f,20f,17f,20f,21f)}
            "hospital","clinic","pharmacy" -> {poly(9f,3f,15f,3f,15f,9f,21f,9f,21f,15f,15f,15f,15f,21f,9f,21f,9f,15f,3f,15f,3f,9f,9f,9f,9f,3f)}
            "fuel","charging_station" -> {poly(4f,21f,4f,4f,14f,4f,14f,21f,2f,21f,16f,21f);poly(14f,12f,17f,12f,18f,17f,21f,17f,21f,9f,18f,6f);l(6f,10f,12f,10f)}
            "cafe","restaurant" -> {poly(4f,8f,16f,8f,16f,17f,13f,20f,7f,20f,4f,17f,4f,8f);poly(16f,10f,21f,10f,21f,14f,16f,16f);l(8f,2f,8f,5f);l(12f,2f,12f,5f)}
            "Toolkit" -> {poly(13f,2f,5f,14f,11f,14f,10f,22f,19f,10f,13f,10f,13f,2f)}
            else -> {circle(12f,12f,9f);circle(12f,12f,3f)}
        }
    }
}
