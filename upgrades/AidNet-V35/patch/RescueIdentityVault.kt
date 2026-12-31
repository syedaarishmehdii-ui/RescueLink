package com.rescuelink.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.max

internal data class IdentityNumbers(val aadhaar:String="",val abha:String="")
internal fun maskNumber(value:String):String=if(value.isBlank())"Not entered"else "•••• "+value.takeLast(4)
private const val KEY_ALIAS="rescuelink_private_id_v32"
internal fun vaultFile(c:Context,id:String)=File(c.filesDir,"rescue_vault_$id.enc")
@Synchronized private fun key():SecretKey{
    val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
    val old=ks.getKey(KEY_ALIAS,null) as? SecretKey
    if(old!=null)return old
    val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
    generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
    return generator.generateKey()
}
internal fun encrypt(c:Context,id:String,plain:ByteArray){
    val cipher=Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE,key())
    val iv=cipher.iv
    require(iv.size==12)
    cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
    val data=cipher.doFinal(plain)
    val atomic=AtomicFile(vaultFile(c,id))
    val stream=atomic.startWrite()
    try{stream.write(iv);stream.write(data);atomic.finishWrite(stream)}
    catch(e:Exception){atomic.failWrite(stream);throw e}
}
internal fun decrypt(c:Context,id:String):ByteArray?{
    val file=vaultFile(c,id)
    if(!file.exists()||file.length() !in 29..15_000_000)return null
    return runCatching{
        val content=AtomicFile(file).readFully()
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,content.copyOfRange(0,12)))
        cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
        cipher.doFinal(content,12,content.size-12)
    }.getOrNull()
}
internal fun getIdentityNumbers(c:Context)=runCatching{val b=decrypt(c,"numbers")?:return@runCatching IdentityNumbers();JSONObject(String(b,Charsets.UTF_8)).let{IdentityNumbers(it.optString("aadhaar"),it.optString("abha"))}}.getOrDefault(IdentityNumbers())
internal fun storeIdentityNumbers(c:Context,n:IdentityNumbers):Boolean=runCatching{
    require(n.aadhaar.isEmpty()||n.aadhaar.matches(Regex("[0-9]{12}")))
    require(n.abha.isEmpty()||n.abha.matches(Regex("[0-9]{14}")))
    if(n.aadhaar.isEmpty()&&n.abha.isEmpty()){AtomicFile(vaultFile(c,"numbers")).delete();return@runCatching true}
    encrypt(c,"numbers",JSONObject().put("aadhaar",n.aadhaar).put("abha",n.abha).toString().toByteArray(Charsets.UTF_8));true
}.getOrDefault(false)
private fun secureImage(c:Context,id:String):Bitmap?=decrypt(c,id)?.let{BitmapFactory.decodeByteArray(it,0,it.size)}
private fun saveImage(c:Context,id:String,bitmap:Bitmap){
    val bytes=ByteArrayOutputStream().use{out->check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,out));out.toByteArray()}
    encrypt(c,id,bytes)
}
private suspend fun importIdentityImage(c:Context,uri:Uri,id:String)=withContext(Dispatchers.IO){
    runCatching{
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        c.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,bounds)}
        require(bounds.outWidth>0&&bounds.outHeight>0)
        var sample=1;while(max(bounds.outWidth,bounds.outHeight)/sample>1800)sample*=2
        val bitmap=c.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}?:error("Image unavailable")
        try{saveImage(c,id,bitmap)}finally{bitmap.recycle()}
        true
    }.getOrDefault(false)
}
private val imageIds=linkedMapOf("aadhaar_front" to "Aadhaar front","aadhaar_back" to "Aadhaar back","abha_front" to "ABHA front","abha_back" to "ABHA back")
@Composable internal fun PrivateIdentityPanel(c:RescueController,numbers:IdentityNumbers,onSaved:(IdentityNumbers)->Unit){
    var aadhaar by remember(numbers){mutableStateOf(numbers.aadhaar)}
    var abha by remember(numbers){mutableStateOf(numbers.abha)}
    var reveal by remember{mutableStateOf(false)}
    var selectedDocument by remember{mutableStateOf("aadhaar")}
    var pending by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var saved by remember{mutableStateOf<Set<String>>(emptySet())}
    var preview by remember{mutableStateOf<Bitmap?>(null)}
    var previewGroup by remember{mutableStateOf<String?>(null)}
    var previewSide by remember{mutableStateOf("front")}
    var previewBusy by remember{mutableStateOf(false)}
    var remove by remember{mutableStateOf<String?>(null)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(Unit){
        saved=withContext(Dispatchers.IO){
            // Migrate ABHA images from the earlier app-private format only after successful encryption.
            for((old,id) in listOf("health_front" to "abha_front","health_back" to "abha_back")){
                val f=File(c.activity.filesDir,"rescue_$old.jpg")
                if(f.isFile&&!vaultFile(c.activity,id).isFile)runCatching{
                    val bitmap=BitmapFactory.decodeFile(f.absolutePath)?:error("Image unavailable")
                    try{saveImage(c.activity,id,bitmap);f.delete()}finally{bitmap.recycle()}
                }
            }
            imageIds.keys.filter{vaultFile(c.activity,it).isFile}.toSet()
        }
    }
    LaunchedEffect(previewGroup,previewSide,saved){
        preview=null
        val group=previewGroup?:return@LaunchedEffect
        val id="${group}_${previewSide}"
        if(id in saved){
            previewBusy=true
            try{preview=withContext(Dispatchers.IO){secureImage(c.activity,id)}}finally{previewBusy=false}
        }else previewBusy=false
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        val id=pending;pending=""
        if(uri!=null&&id in imageIds.keys)scope.launch{
            busy=true
            val ok=importIdentityImage(c.activity,uri,id)
            if(ok)saved=saved+id
            c.toast(if(ok)"Document saved privately"else"Could not securely save the image")
            busy=false
        }
    }
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Your documents",fontSize=19.sp,fontWeight=FontWeight.Bold)
            Text("Optional. Only import your own genuine documents. Encrypted locally; not shared with SOS or AI.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                listOf("aadhaar" to "Aadhaar","abha" to "ABHA").forEach{(id,label)->
                    FilterChip(selected=selectedDocument==id,onClick={selectedDocument=id;reveal=false},label={Text(label)},modifier=Modifier.weight(1f))
                }
            }
            if(selectedDocument=="aadhaar")OutlinedTextField(aadhaar,{aadhaar=it.filter(Char::isDigit).take(12)},Modifier.fillMaxWidth(),label={Text("Aadhaar number (12 digits)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),visualTransformation=if(reveal)VisualTransformation.None else PasswordVisualTransformation())
            if(selectedDocument=="abha")OutlinedTextField(abha,{abha=it.filter(Char::isDigit).take(14)},Modifier.fillMaxWidth(),label={Text("ABHA number (14 digits)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),visualTransformation=if(reveal)VisualTransformation.None else PasswordVisualTransformation())
            TextButton(onClick={reveal=!reveal}){Text(if(reveal)"Hide full numbers"else"Show full numbers while editing")}
            Button(onClick={
                if((aadhaar.isNotEmpty()&&aadhaar.length!=12)||(abha.isNotEmpty()&&abha.length!=14)){c.toast("Enter the complete numbers or leave blank")}
                else{val n=IdentityNumbers(aadhaar,abha);if(storeIdentityNumbers(c.activity,n)){onSaved(n);reveal=false;c.toast("Private identity saved")}else c.toast("Secure storage unavailable")}
            },modifier=Modifier.fillMaxWidth()){Text("Save identity details")}
            val selectedNumber=if(selectedDocument=="aadhaar")numbers.aadhaar else numbers.abha
            if(selectedNumber.isNotBlank())TextButton(onClick={
                val next=if(selectedDocument=="aadhaar")numbers.copy(aadhaar="")else numbers.copy(abha="")
                if(storeIdentityNumbers(c.activity,next)){onSaved(next);reveal=false;c.toast("Selected number removed")}
            }){Text("Remove saved number")}
            HorizontalDivider()
            Text("My identity cards",fontWeight=FontWeight.Bold,fontSize=19.sp)
            listOf("aadhaar" to "Aadhaar","abha" to "ABHA").filter{it.first==selectedDocument}.forEach{(group,label)->
                val front="${group}_front";val back="${group}_back"
                val hasFront=front in saved;val hasBack=back in saved
                val all=if(group=="aadhaar")numbers.aadhaar else numbers.abha
                Surface(shape=RoundedCornerShape(18.dp),color=Color.White,border=BorderStroke(1.dp,Color(0xFFE0E3E5)),modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f)){Text(label,color=Color(0xFF172028),fontSize=21.sp,fontWeight=FontWeight.Bold);Text("Your saved document",fontSize=11.sp,color=Color(0xFF697078))}
                            Surface(shape=RoundedCornerShape(10.dp),color=if(hasFront||hasBack)Color(0xFFE4F5ED)else Color(0xFFFFF0DF)){Text(if(hasFront||hasBack)"Saved"else"Not added",Modifier.padding(horizontal=9.dp,vertical=6.dp),color=if(hasFront||hasBack)Color(0xFF168052)else Color(0xFFA96319),fontSize=10.sp,fontWeight=FontWeight.Bold)}
                        }
                        HorizontalDivider(color=Color(0xFFE6E8EB))
                        Text(maskNumber(all),color=Color(0xFF172028),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Text(if(hasFront)"Front saved"else"Front missing",Modifier.weight(1f),fontSize=11.sp,color=Color(0xFF697078))
                            Text(if(hasBack)"Back saved"else"Back missing",Modifier.weight(1f),fontSize=11.sp,color=Color(0xFF697078))
                        }
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedButton(onClick={pending=front;picker.launch("image/*")},modifier=Modifier.weight(1f),enabled=!busy){Text(if(hasFront)"Replace front" else "Add front",fontSize=12.sp)}
                    OutlinedButton(onClick={pending=back;picker.launch("image/*")},modifier=Modifier.weight(1f),enabled=!busy){Text(if(hasBack)"Replace back" else "Add back",fontSize=12.sp)}
                }
                if(hasFront||hasBack){
                    Button(onClick={previewSide=if(hasFront)"front"else"back";previewGroup=group},modifier=Modifier.fillMaxWidth(),enabled=!busy){Text("Open $label card")}
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        if(hasFront)TextButton(onClick={remove=front},enabled=!busy){Text("Remove front",fontSize=11.sp)}
                        if(hasBack)TextButton(onClick={remove=back},enabled=!busy){Text("Remove back",fontSize=11.sp)}
                    }
                }
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    previewGroup?.let{group->Dialog(onDismissRequest={previewGroup=null;preview=null}){
        Surface(shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(if(group=="aadhaar")"Aadhaar"else"ABHA",fontWeight=FontWeight.Bold,fontSize=21.sp)
                        Text(if(previewSide=="front")"Original front"else"Original back",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick={previewGroup=null;preview=null}){Text("Close")}
                }
                Surface(shape=RoundedCornerShape(18.dp),color=Color.White,border=BorderStroke(1.dp,Color(0xFFDDE2E6)),modifier=Modifier.fillMaxWidth()){
                    Box(Modifier.fillMaxWidth().heightIn(min=132.dp,max=460.dp).padding(7.dp),contentAlignment=Alignment.Center){
                        val bmp=preview
                        if(previewBusy)CircularProgressIndicator()
                        else if(bmp!=null)Image(bmp.asImageBitmap(),"Original ${previewSide} image",Modifier.fillMaxWidth().heightIn(max=430.dp),contentScale=ContentScale.Fit)
                        else Text(if("${group}_${previewSide}" in saved)"Image unavailable"else"No image imported",color=Color(0xFF555D64),fontSize=13.sp)
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    OutlinedButton(onClick={previewSide="front"},modifier=Modifier.weight(1f),enabled=previewSide!="front"){Text("Front")}
                    OutlinedButton(onClick={previewSide="back"},modifier=Modifier.weight(1f),enabled=previewSide!="back"){Text("Back")}
                }
                Text("Original uploaded image · stored privately on your device.",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }}
    remove?.let{id->AlertDialog(onDismissRequest={remove=null},title={Text("Remove saved image?")},text={Text("The original file in your gallery is not changed.")},confirmButton={Button(onClick={AtomicFile(vaultFile(c.activity,id)).delete();saved=saved-id;remove=null}){Text("Remove")}},dismissButton={TextButton(onClick={remove=null}){Text("Cancel")}})}
}
