package com.rescuelink.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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

@Composable internal fun FirstLaunchSetup(c:RescueController,requestLocation:()->Unit,requestSms:()->Unit){
    val prefs=remember{c.activity.getSharedPreferences("rescue_setup_32",Context.MODE_PRIVATE)}
    var showSetup by remember{mutableStateOf(!prefs.getBoolean("completed",false))}
    var askSms by remember{mutableStateOf(false)}
    var asked by remember{mutableStateOf(false)}
    fun finish(){prefs.edit().putBoolean("completed",true).apply();showSetup=false}
    LaunchedEffect(showSetup){
        if(showSetup&&!asked&&!c.hasLocation()){
            asked=true
            requestLocation()
        }
    }
    if(showSetup) AlertDialog(onDismissRequest={finish()},title={Text("Set up your safety",fontWeight=FontWeight.Bold)},text={
        Column(Modifier.heightIn(max=490.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Choose the features you want to enable. Online maps request the viewed area from OpenStreetMap. You can switch Explore to offline at any time.")
            Text("Location",fontWeight=FontWeight.Bold)
            Text("Allows the app to find your position and include the last GPS fix in an SOS if you choose to send one.",fontSize=13.sp)
            OutlinedButton(onClick=requestLocation,modifier=Modifier.fillMaxWidth()){Text(if(c.fix!=null)"Refresh GPS" else "Allow GPS")}
            HorizontalDivider()
            Text("Trusted contacts",fontWeight=FontWeight.Bold)
            Text("${c.contacts.size} saved. Only the contact you choose is imported. Broad phonebook access is not required.",fontSize=13.sp)
            ContactPickerButton(c)
            HorizontalDivider()
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Shake to SOS",fontWeight=FontWeight.Bold);Text("When the app is open. Can activate accidentally; only enable if you understand this.",fontSize=12.sp)}
                Switch(c.shakeArmed,{c.armShake(it)})
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("Automatic emergency SMS",fontWeight=FontWeight.Bold);Text("Optional. Sends real messages after SOS activation. Carrier fees may apply.",fontSize=12.sp)}
                Switch(c.autoSms,{if(it)askSms=true else c.updateAutoSms(false)})
            }
        }
    },confirmButton={Button(onClick={finish()}){Text("Continue")}},dismissButton={TextButton(onClick={finish()}){Text("Skip for now")}})
    if(askSms)AlertDialog(onDismissRequest={askSms=false},title={Text("Enable real SMS?")},text={Text("Every saved emergency contact can receive a real SOS message, including when shake SOS is enabled. Confirm that you have consent to send these messages. Keep disabled during demonstrations.")},confirmButton={Button(onClick={askSms=false;if(c.contacts.isEmpty())c.toast("Add a trusted contact first")else if(c.hasSmsPermission())c.updateAutoSms(true)else requestSms()}){Text("Enable SMS")}},dismissButton={TextButton(onClick={askSms=false}){Text("Cancel")}})
}
