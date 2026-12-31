package com.rescuelink.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun ContactPickerButton(c:RescueController){
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(result.resultCode==Activity.RESULT_OK){
            val uri=result.data?.data
            val contact=runCatching{
                uri?.let{u->c.activity.contentResolver.query(u,arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,ContactsContract.CommonDataKinds.Phone.NUMBER),null,null,null)?.use{cursor->
                    if(cursor.moveToFirst())Pair(cursor.getString(0).orEmpty(),cursor.getString(1).orEmpty()) else null
                }}
            }.getOrNull()
            if(contact!=null && c.addContact(contact.first,contact.second))c.toast("Emergency contact added")
            else c.toast("Could not add this number. You can enter it manually in Safety.")
        }
    }
    OutlinedButton(onClick={runCatching{picker.launch(Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI))}.onFailure{c.toast("No contact picker. Add the number manually in Safety.")}},modifier=Modifier.fillMaxWidth()){Text("Choose from phone contacts")}
}

@Composable internal fun SecureRecordScreen(c:RescueController){
    DisposableEffect(c){
        c.enterSecureRecord()
        onDispose{c.leaveSecureRecord()}
    }
}

@Composable internal fun RecordRow(title:String,detail:String,icon:String,onClick:()->Unit){
    val theme=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick=onClick).padding(vertical=9.dp,horizontal=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
        Box(Modifier.size(39.dp).background(theme.surfaceVariant,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Glyph(icon,theme.onSurface,21)}
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=15.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(detail,fontSize=12.sp,color=theme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Text("›",fontSize=26.sp,color=theme.onSurfaceVariant)
    }
}

@Composable internal fun PersonalOverview(c:RescueController,back:()->Unit,go:(String)->Unit,openSetup:()->Unit)=PersonPage("Profile","Your personal information",back){
    SecureRecordScreen(c)
    val person=remember(c.profileRevision){loadPerson(c.activity)}
    val complete=profileMissing(person).isEmpty()
    PersonPanel{
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
            ProfileAvatar(c,{go("Edit profile")})
            Column(Modifier.weight(1f)){
                Text(person.name.ifBlank{"Your profile"},fontSize=22.sp,fontWeight=FontWeight.Bold)
                Text(if(complete)"Profile complete"else"Complete your profile",fontSize=12.sp,color=if(complete)Color(0xFF27A56D)else Color(0xFFF18B27))
            }
        }
        if(person.email.isNotBlank())PersonMuted(person.email)
        if(person.phone.isNotBlank())PersonMuted(person.phone)
        PersonButton("Edit personal details",{go("Edit profile")})
    }
    PersonPanel{
        RecordRow("Medical ID","Health, documents and insurance","medical",{go("Medical ID")})
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
        RecordRow("Setup guide","Update or complete your local records","Safety",openSetup)
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.35f))
        Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Text("Appearance",fontWeight=FontWeight.SemiBold);PersonMuted(if(c.dark)"Dark theme"else"Light theme")}
            Switch(checked=c.dark,onCheckedChange={if(it!=c.dark)c.toggleTheme()})
        }
    }
    PersonMuted("No account or online sign-in. Your saved information remains on this device.")
}

@Composable internal fun ContactForm(c:RescueController){
    var name by remember{mutableStateOf("")}
    var phone by remember{mutableStateOf("")}
    PersonField(name,{name=it.take(60)},"Contact name")
    PersonField(phone,{phone=it.take(21)},"Phone including country code")
    PersonButton("Add emergency contact",{
        if(c.addContact(name,phone)){name="";phone="";c.toast("Contact added")}
        else c.toast("Enter a valid new name and number (maximum 20)")
    })
    ContactPickerButton(c)
}

@Composable internal fun AidNetSetup(c:RescueController,requestLocation:()->Unit,requestSms:()->Unit,finish:()->Unit){
    val names=listOf("Personal profile","Medical details","Identity documents","Health insurance","Trusted contacts","Permissions")
    val subtitles=listOf("Create a local profile, with no sign-in.","Add only the health information you choose to carry.","Save optional Aadhaar and ABHA cards.","Add insurance policy details or an existing certificate.","Choose people you trust to contact in an emergency.","Enable only the features you want to use.")
    var step by rememberSaveable{mutableIntStateOf(0)}
    val theme=MaterialTheme.colorScheme
    SecureRecordScreen(c)
    fun advance(){if(step<names.lastIndex)step++ else finish()}
    BackHandler { if(step>0)step-- else finish() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal=19.dp,vertical=10.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Image(painterResource(R.drawable.rescuelink_logo),"AidNet logo",Modifier.size(35.dp))
            Text("AidNet",fontSize=22.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            TextButton(onClick=finish){Text("Finish later",fontSize=12.sp)}
        }
        Row(Modifier.fillMaxWidth().padding(top=10.dp,bottom=8.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            names.indices.forEach{i->Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if(i<=step)theme.primary else theme.outline.copy(alpha=.45f)))}
        }
        Text("Step ${step+1} of ${names.size}",fontSize=12.sp,color=theme.onSurfaceVariant)
        Text(names[step],fontSize=27.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.6).sp)
        Text(subtitles[step],fontSize=13.sp,color=theme.onSurfaceVariant,modifier=Modifier.padding(top=4.dp,bottom=10.dp))
        key(step){
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
                when(step){
                    0->{
                        PersonMuted("All fields are optional. A photo is not required. You can skip or edit this later.")
                        ProfileForm(c,onSaved={advance()})
                    }
                    1->HealthDetailsForm(c,onSaved={advance()})
                    2->{
                        var numbers by remember{mutableStateOf(getIdentityNumbers(c.activity))}
                        PrivateIdentityPanel(c,numbers,{numbers=it})
                        PersonMuted("Save numbers or import existing cards before continuing. You can skip this step.")
                    }
                    3->InsuranceForm(c)
                    4->PersonPanel{
                        Text("${c.contacts.size} trusted contacts saved",fontWeight=FontWeight.Bold,fontSize=16.sp)
                        ContactForm(c)
                        if(c.contacts.isNotEmpty())for(person in c.contacts){Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            Box(Modifier.size(34.dp).background(theme.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Text(firstInitial(person.name).ifBlank{"?"},fontWeight=FontWeight.Bold)}
                            Column(Modifier.weight(1f)){Text(person.name,fontWeight=FontWeight.SemiBold);PersonMuted(person.phone)}
                        }}
                    }
                    5->{
                        PersonPanel{
                            Text("Location",fontWeight=FontWeight.Bold,fontSize=17.sp)
                            PersonMuted("GPS helps place you on maps and prepare a location link for SOS.")
                            PersonButton(if(c.hasLocation())"Refresh location"else"Enable location",requestLocation)
                        }
                        PersonPanel{
                            Text("Shake to SOS",fontWeight=FontWeight.Bold,fontSize=17.sp)
                            Row(verticalAlignment=Alignment.CenterVertically){Text("Optional while AidNet is open",Modifier.weight(1f),fontSize=13.sp);Switch(c.shakeArmed,{c.armShake(it)})}
                            PersonMuted("Accidental shakes can trigger SOS. Keep disabled unless you want this.")
                        }
                        SmsPanel(c,requestSms)
                        PersonMuted("Bluetooth and camera permissions are requested only when using those features. You can change safety permissions later.")
                    }
                }
            }
        }
        HorizontalDivider(color=theme.outline.copy(alpha=.5f))
        Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
            if(step>0)OutlinedButton(onClick={step--},modifier=Modifier.weight(1f)){Text("Back")}
            Button(onClick={advance()},modifier=Modifier.weight(1.5f),shape=RoundedCornerShape(14.dp)){
                Text(when(step){0,1->"Skip step";names.lastIndex->"Finish setup";else->"Continue"})
            }
        }
        TextButton(onClick={c.dial()},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Emergency dialer · 112 (India)",color=Color(0xFFEF253D),fontSize=12.sp)}
    }
}
