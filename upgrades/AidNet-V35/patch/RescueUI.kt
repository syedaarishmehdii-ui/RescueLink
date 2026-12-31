package com.rescuelink.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
    val setupPrefs=remember{c.activity.getSharedPreferences("aidnet_setup_v35",android.content.Context.MODE_PRIVATE)}
    var showSetup by rememberSaveable{mutableStateOf(!setupPrefs.getBoolean("completed",false))}
    fun finishSetup(){setupPrefs.edit().putBoolean("completed",true).apply();showSetup=false;page="Home"}

    val tabs=listOf("Home","Explore","Safety","Activity","Help AI")
    fun go(p:String) { page=p }
    BackHandler(!showSetup&&page!="Home") { page=when(page){
        "First-aid guides"->"Help AI"
        "Health details","Identity documents","Health insurance"->"Medical ID"
        "Contacts","Medical ID","Toolkit","Emergency options"->"Safety"
        "Edit profile"->"Profile"
        else->"Home"
    } }
    SideEffect {
        val window=c.activity.window
        androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
            isAppearanceLightStatusBars=!c.dark; isAppearanceLightNavigationBars=!c.dark
        }
    }
    MaterialTheme(colorScheme=scheme) {
        if(showSetup){
            Surface(Modifier.fillMaxSize(),color=C.background){
                AidNetSetup(c,requestLocation,requestSms,::finishSetup)
            }
        }else{
        Scaffold(containerColor=C.background,bottomBar={
            Surface(color=C.background,shadowElevation=0.dp) {
                Column { HorizontalDivider(color=C.outline.copy(alpha=.6f))
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=5.dp,vertical=7.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
                        tabs.forEach { tab ->
                            val selected=page==tab || (tab=="Safety" && page in listOf("Contacts","Medical ID","Toolkit","Emergency options","Health details","Identity documents","Health insurance")) || (tab=="Help AI" && page=="First-aid guides") || (tab=="Explore" && page=="Downloads") || (tab=="Home" && page=="Live location")
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { if(tab=="Explore") filter="all"; go(tab) }.padding(vertical=5.dp), horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(44.dp,31.dp).clip(RoundedCornerShape(15.dp)).background(if(selected) C.surfaceVariant else Color.Transparent),contentAlignment=Alignment.Center) { Glyph(tab, if(selected) C.onBackground else C.onSurfaceVariant,21) }
                                Text(tab,fontSize=9.sp,fontWeight=if(selected) FontWeight.Bold else FontWeight.Medium,color=if(selected) C.onBackground else C.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                val current=page
                when(current) {
                    "Home" -> Home(c,requestLocation,{confirmSOS=true},::go,{ filter=it; go("Explore") })
                    "Explore" -> MapFirstExplore(c,filter,requestLocation)
                    "Downloads" -> Downloads(c,{go("Explore")})
                    "Help AI" -> AidNetChat(c,{go("First-aid guides")},{filter="hospital";go("Explore")},{go("Contacts")})
                    "First-aid guides" -> RescueAid(c,{go("Help AI")},{filter="hospital";go("Explore")})
                    "Live location" -> LiveLocationPage(c,{go("Home")},requestLocation,{filter="all";go("Explore")})
                    "Safety" -> Safety(c,::go)
                    "Contacts" -> Contacts(c,{go("Safety")})
                    "Medical ID" -> MedicalIdentityPage(c,{go("Safety")},::go)
                    "Health details" -> HealthDetailsPage(c,{go("Medical ID")})
                    "Identity documents" -> IdentityDocumentsPage(c,{go("Medical ID")})
                    "Health insurance" -> InsurancePage(c,{go("Medical ID")})
                    "Emergency options" -> EmergencyOptions(c,{go("Safety")},requestSms)
                    "Toolkit" -> Toolkit(c,{go("Safety")})
                    "Activity" -> UsefulActivity(c)
                    "Wearables" -> UsefulActivity(c)
                    "Profile" -> PersonalOverview(c,{go("Home")},::go,{showSetup=true})
                    "Edit profile" -> PersonalProfile(c,{go("Profile")})
                    else -> Home(c,requestLocation,{confirmSOS=true},::go,{filter=it;go("Explore")})
                }
            }
        }
        if(confirmSOS) AlertDialog(onDismissRequest={confirmSOS=false},title={Text("Activate SOS?")},text={Text("This records an emergency. "+if(c.autoSms) "REAL SMS will be submitted to ${c.contacts.size} trusted contact(s)." else "Automatic SMS is off. You can send a message manually.")},confirmButton={Button(onClick={confirmSOS=false;c.startSOS()},colors=ButtonDefaults.buttonColors(containerColor=Red,contentColor=Color.White)){Text("Activate SOS")}},dismissButton={TextButton(onClick={confirmSOS=false}){Text("Cancel")}})
        }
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
        Image(painterResource(R.drawable.rescuelink_logo),"AidNet logo",Modifier.size(42.dp))
        Spacer(Modifier.width(10.dp)); Text("AidNet",fontSize=23.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.8).sp,modifier=Modifier.weight(1f))
        ProfileAvatar(c,{go("Profile")})
    }
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Text(if(c.active!=null) "Emergency active" else "Your safety, first.",fontSize=35.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1.5).sp,lineHeight=39.sp)
        Muted(if(c.active!=null) "Stay where it is safe and contact someone you trust." else "Emergency tools and offline assistance.")
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Pill(if(c.online) "Online" else "Offline",c.online)
        Pill(if(c.fix==null) "GPS pending" else if(c.now-c.fix!!.time>120000) "Last GPS" else "GPS ready",c.fix?.let { c.now-it.time<120000 }==true)
        Pill(if(c.battery>=0) "${c.battery}%" else "Battery —")
    }
    HeroSOS(c.active!=null,onSOS)
    if(c.active!=null) Panel {
        Text("SOS is active",color=Red,fontWeight=FontWeight.Bold)
        Muted(c.smsStatus)
        FullAction("I'm safe · end SOS",c::safe)
        FullAction("Dial 112 · India",{c.dial()},red=true)
        Text("Call trusted contacts",fontWeight=FontWeight.SemiBold)
        if(c.contacts.isEmpty())Muted("No trusted contacts saved.")
        c.contacts.forEach{t->
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Box(Modifier.size(37.dp).background(C.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Text(firstInitial(t.name).ifBlank{"?"},fontWeight=FontWeight.Bold)}
                Column(Modifier.weight(1f)){Text(t.name,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis);Muted(t.phone)}
                OutlinedButton(onClick={c.message(t)},contentPadding=PaddingValues(horizontal=8.dp)){Text("SMS",fontSize=12.sp)}
                Button(onClick={c.dial(t.phone)},contentPadding=PaddingValues(horizontal=10.dp)){Text("Call",fontSize=12.sp)}
            }
        }
        var confirmSend by remember { mutableStateOf(false) }
        if(c.contacts.isNotEmpty())OutlinedButton(onClick={confirmSend=true},modifier=Modifier.fillMaxWidth()){Text("Send / retry SOS SMS to all")}
        if(confirmSend)AlertDialog(onDismissRequest={confirmSend=false},title={Text("Send real SMS to all?")},text={Text("This can send duplicate messages and may incur carrier fees. SMS delivery is not verified.")},confirmButton={Button(onClick={confirmSend=false;if(c.hasSmsPermission())c.sendEmergencySms()else go("Contacts")}){Text("Send")}},dismissButton={TextButton(onClick={confirmSend=false}){Text("Cancel")}})
        OutlinedButton(onClick={go("Contacts")},modifier=Modifier.fillMaxWidth()){Text("Message or manage contacts")}
    } else {
        Muted("SOS opens a confirmation. No message is sent until you activate it.")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Button(onClick={c.dial()},modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=Red,contentColor=Color.White)){Text("Dial 112")}; OutlinedButton(onClick={go("Contacts")},modifier=Modifier.weight(1f)){Text("Contacts")} }
    }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) { Glyph("Explore",C.onSurface,24); Spacer(Modifier.width(8.dp)); Text("Live location",fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f)); TextButton(onClick=requestLocation){Text("Enable GPS")} }
        c.fix?.let { f->Text("%.5f, %.5f".format(f.lat,f.lon),fontWeight=FontWeight.Medium); Muted("±${f.accuracy.toInt()} m · ${stamp(f.time)}") } ?: Muted(c.gpsStatus)
        FullAction("Open live GPS tracking",{go("Live location")})
    
    }
    PremiumCardShortcut(c,{go("Medical ID")})
}

@Composable private fun Safety(c:RescueController,go:(String)->Unit)=Page {
    Header("Safety","Your essential emergency tools")
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(23.dp),color=C.surface,border=BorderStroke(1.dp,C.outline.copy(alpha=.6f))){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
                Box(Modifier.size(43.dp).background(Red.copy(alpha=.14f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){Glyph("Safety",Red,25)}
                Column(Modifier.weight(1f)){Text("Emergency services",fontSize=18.sp,fontWeight=FontWeight.Bold);Text("Quick access to India's emergency dialer",fontSize=12.sp,color=C.onSurfaceVariant)}
            }
            FullAction("Call 112",{c.dial()},red=true)
        }
    }
    Text("Your safety kit",fontSize=19.sp,fontWeight=FontWeight.Bold)
    Panel{
        RecordRow("Emergency contacts",if(c.contacts.isEmpty())"Add people you trust"else"${c.contacts.size} saved contacts","Contacts",{go("Contacts")})
        HorizontalDivider(color=C.outline.copy(alpha=.4f))
        RecordRow("Medical ID","Health card, identity and insurance","medical",{go("Medical ID")})
        HorizontalDivider(color=C.outline.copy(alpha=.4f))
        RecordRow("Survival toolkit","Flashlight, siren and compass","Toolkit",{go("Toolkit")})
    }
    Panel{RecordRow("Emergency options",if(c.autoSms||c.shakeArmed)"Review active safety features"else"SMS and shake SOS","Safety",{go("Emergency options")})}
}

@Composable private fun EmergencyOptions(c:RescueController,back:()->Unit,requestSms:()->Unit)=Page{
    Header("Emergency options","Choose which features to enable",back)
    Panel{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Shake to SOS",fontWeight=FontWeight.Bold);Muted("Two strong shakes while AidNet is open.")};Switch(c.shakeArmed,{c.armShake(it)})};Muted("Accidental activation is possible. Keep disabled unless you want this feature.")}
    SmsPanel(c,requestSms)
}
@Composable internal fun SmsPanel(c:RescueController,requestSms:()->Unit) {
    var ask by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Automatic emergency SMS",fontWeight=FontWeight.Bold);Muted("Off by default. Real messages and carrier fees may apply.")};Switch(c.autoSms,{if(it)ask=true else c.updateAutoSms(false)})}
        Muted(c.smsStatus); Muted("Requires a supported phone, SIM, signal and SMS permission. Delivery is not verified.")
    }
    if(ask) AlertDialog(onDismissRequest={ask=false},title={Text("Arm real SMS?")},text={Text("Activating SOS (including shake SOS) will submit a real message to every saved contact. Only use numbers you have permission to message. This setting stays armed until you turn it off. New contacts will also receive future SOS SMS.")},confirmButton={Button(onClick={ask=false;if(c.contacts.isEmpty())c.toast("Add emergency contacts first") else if(c.hasSmsPermission())c.updateAutoSms(true) else requestSms()}){Text("Arm SMS")}},dismissButton={TextButton(onClick={ask=false}){Text("Cancel")}})
}
@Composable private fun Contacts(c:RescueController,back:()->Unit)=Page {
    Header("Trusted contacts","People you can reach in an emergency",back)
    var adding by rememberSaveable {mutableStateOf(false)}
    FullAction(if(adding)"Close add contact"else"+ Add emergency contact",{adding=!adding})
    if(adding)Panel{ContactForm(c)}
    if(c.contacts.isEmpty())Panel{Text("No contacts yet",fontWeight=FontWeight.Bold);Muted("Add someone who has agreed to receive emergency messages.")}
    c.contacts.forEachIndexed { i,t -> Panel {
        Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(42.dp).background(C.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Text(firstInitial(t.name).ifBlank{"?"},fontWeight=FontWeight.Bold)};Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(t.name,fontWeight=FontWeight.Bold);Muted(t.phone)};TextButton(onClick={c.removeContact(i)}){Text("Remove")}}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={c.dial(t.phone)},modifier=Modifier.weight(1f)){Text("Call")};Button(onClick={c.message(t)},modifier=Modifier.weight(1f)){Text("Message")}}
    } }
}
@Composable private fun Toolkit(c:RescueController,back:()->Unit)=Page {
    Header("Survival toolkit","Works without data connection",back)
    Panel { Text("Compass",fontWeight=FontWeight.Bold);Text(if(c.compassAvailable)"${c.compass.roundToInt()}° magnetic" else "Sensor unavailable",fontSize=34.sp,fontWeight=FontWeight.Bold);Muted("Magnetic heading is approximate. Calibrate your phone and keep away from metal.") }
    Panel { Text("Emergency siren",fontWeight=FontWeight.Bold);FullAction(if(c.siren)"Stop siren" else "Play siren",c::toggleSiren,red=c.siren);Muted("Uses phone alarm audio while app is open.") }
    Panel { Text("Flashlight",fontWeight=FontWeight.Bold);FullAction(if(c.torch)"Turn off" else "Turn on",c::toggleTorch);Muted("Requires supported hardware.") }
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

@Composable internal fun Glyph(name:String,color:Color,dim:Int) {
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
            "Wearables" -> {poly(7f,6f,17f,6f,17f,18f,7f,18f,7f,6f);poly(9f,6f,9f,2f,15f,2f,15f,6f);poly(9f,18f,9f,22f,15f,22f,15f,18f);l(9f,12f,15f,12f)}
            "Help AI" -> {poly(3f,4f,21f,4f,21f,17f,10f,17f,5f,22f,5f,17f,3f,17f,3f,4f);l(8f,10f,16f,10f);l(12f,7f,12f,13f)}
            "Activity" -> {poly(2f,12f,6f,12f,9f,5f,13f,19f,16f,12f,22f,12f)}
            "Profile","Contacts" -> {circle(12f,7f,4f);poly(4f,21f,4f,17f,7f,14f,17f,14f,20f,17f,20f,21f)}
            "hospital","clinic","pharmacy" -> {poly(9f,3f,15f,3f,15f,9f,21f,9f,21f,15f,15f,15f,15f,21f,9f,21f,9f,15f,3f,15f,3f,9f,9f,9f,9f,3f)}
            "fuel","charging_station" -> {poly(4f,21f,4f,4f,14f,4f,14f,21f,2f,21f,16f,21f);poly(14f,12f,17f,12f,18f,17f,21f,17f,21f,9f,18f,6f);l(6f,10f,12f,10f)}
            "cafe","restaurant" -> {poly(4f,8f,16f,8f,16f,17f,13f,20f,7f,20f,4f,17f,4f,8f);poly(16f,10f,21f,10f,21f,14f,16f,16f);l(8f,2f,8f,5f);l(12f,2f,12f,5f)}
            "identity" -> {poly(3f,5f,21f,5f,21f,19f,3f,19f,3f,5f);circle(8f,10f,2f);poly(5f,16f,6f,13f,10f,13f,11f,16f);l(14f,10f,18f,10f);l(14f,14f,18f,14f)}
            "insurance" -> {poly(12f,2f,21f,6f,20f,14f,17f,19f,12f,22f,7f,19f,4f,14f,3f,6f,12f,2f);l(8f,12f,16f,12f);l(12f,8f,12f,16f)}
            "medical" -> {poly(9f,3f,15f,3f,15f,9f,21f,9f,21f,15f,15f,15f,15f,21f,9f,21f,9f,15f,3f,15f,3f,9f,9f,9f,9f,3f)}
            "Toolkit" -> {poly(13f,2f,5f,14f,11f,14f,10f,22f,19f,10f,13f,10f,13f,2f)}
            else -> {circle(12f,12f,9f);circle(12f,12f,3f)}
        }
    }
}
