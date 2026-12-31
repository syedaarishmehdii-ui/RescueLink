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
private fun vaultFile(c:Context,id:String)=File(c.filesDir,"rescue_vault_$id.enc")
@Synchronized private fun key():SecretKey{
    val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
    val old=ks.getKey(KEY_ALIAS,null) as? SecretKey
    if(old!=null)return old
    val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
    generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
    return generator.generateKey()
}
private fun encrypt(c:Context,id:String,plain:ByteArray){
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
private fun decrypt(c:Context,id:String):ByteArray?{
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
    var pending by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var saved by remember{mutableStateOf<Set<String>>(emptySet())}
    var preview by remember{mutableStateOf<Bitmap?>(null)}
    var previewTitle by remember{mutableStateOf("")}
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
            Text("Private identity details",fontSize=19.sp,fontWeight=FontWeight.Bold)
            Text("Optional. Enter your own numbers and import only genuine existing documents. RescueLink does not issue or verify Aadhaar or ABHA. Numbers and images use on-device encryption; they are not included in messages, AI, web or PDF.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(aadhaar,{aadhaar=it.filter(Char::isDigit).take(12)},Modifier.fillMaxWidth(),label={Text("Aadhaar number (12 digits)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),visualTransformation=if(reveal)VisualTransformation.None else PasswordVisualTransformation())
            OutlinedTextField(abha,{abha=it.filter(Char::isDigit).take(14)},Modifier.fillMaxWidth(),label={Text("ABHA number (14 digits)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),visualTransformation=if(reveal)VisualTransformation.None else PasswordVisualTransformation())
            TextButton(onClick={reveal=!reveal}){Text(if(reveal)"Hide full numbers"else"Show full numbers while editing")}
            Button(onClick={
                if((aadhaar.isNotEmpty()&&aadhaar.length!=12)||(abha.isNotEmpty()&&abha.length!=14)){c.toast("Enter the complete numbers or leave blank")}
                else{val n=IdentityNumbers(aadhaar,abha);if(storeIdentityNumbers(c.activity,n)){onSaved(n);reveal=false;c.toast("Private identity saved")}else c.toast("Secure storage unavailable")}
            },modifier=Modifier.fillMaxWidth()){Text("Save identity details")}
            if(numbers.aadhaar.isNotBlank()||numbers.abha.isNotBlank())TextButton(onClick={if(storeIdentityNumbers(c.activity,IdentityNumbers())){onSaved(IdentityNumbers());reveal=false;c.toast("Numbers removed")}}){Text("Remove saved numbers")}
            HorizontalDivider()
            Text("Original card photos",fontWeight=FontWeight.Bold,fontSize=17.sp)
            imageIds.forEach{(id,label)->
                Text(label,fontWeight=FontWeight.Medium,fontSize=14.sp)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    OutlinedButton(onClick={pending=id;picker.launch("image/*")},modifier=Modifier.weight(1f),enabled=!busy){Text(if(id in saved)"Replace" else "Import")}
                    if(id in saved){
                        OutlinedButton(onClick={scope.launch{busy=true;val bmp=withContext(Dispatchers.IO){secureImage(c.activity,id)};if(bmp!=null){previewTitle=label;preview=bmp}else c.toast("Image could not be opened");busy=false}},modifier=Modifier.weight(1f),enabled=!busy){Text("View")}
                        TextButton(onClick={remove=id},enabled=!busy){Text("Remove")}
                    }
                }
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    preview?.let{bmp->Dialog(onDismissRequest={preview=null}){Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surface){Column(Modifier.padding(12.dp)){Text(previewTitle,fontWeight=FontWeight.Bold);Image(bmp.asImageBitmap(),previewTitle,Modifier.fillMaxWidth().heightIn(max=470.dp),contentScale=ContentScale.Fit);TextButton(onClick={preview=null}){Text("Close")}}}}}
    remove?.let{id->AlertDialog(onDismissRequest={remove=null},title={Text("Remove saved image?")},text={Text("The original file in your gallery is not changed.")},confirmButton={Button(onClick={AtomicFile(vaultFile(c.activity,id)).delete();saved=saved-id;remove=null}){Text("Remove")}},dismissButton={TextButton(onClick={remove=null}){Text("Cancel")}})}
}
