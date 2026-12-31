package com.rescuelink.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

internal data class InsuranceInfo(
    val provider:String="",val policy:String="",val holder:String="",val plan:String="",val expires:String="",val helpline:String=""
)
private const val INSURANCE_META="insurance_details_v35"
private const val INSURANCE_CERT="insurance_certificate_v35"
private const val CERT_LIMIT=10*1024*1024
internal fun readInsurance(c:Context):InsuranceInfo=runCatching{
    val b=decrypt(c,INSURANCE_META)?:return@runCatching InsuranceInfo()
    val j=JSONObject(String(b,Charsets.UTF_8))
    InsuranceInfo(j.optString("provider"),j.optString("policy"),j.optString("holder"),j.optString("plan"),j.optString("expires"),j.optString("helpline"))
}.getOrDefault(InsuranceInfo())
private fun saveInsurance(c:Context,item:InsuranceInfo):Boolean=runCatching{
    val j=JSONObject().put("provider",item.provider).put("policy",item.policy).put("holder",item.holder).put("plan",item.plan).put("expires",item.expires).put("helpline",item.helpline)
    encrypt(c,INSURANCE_META,j.toString().toByteArray(Charsets.UTF_8));true
}.getOrDefault(false)
internal fun hasInsuranceCertificate(c:Context)=vaultFile(c,INSURANCE_CERT).isFile
private fun isPdf(bytes:ByteArray)=bytes.size>=5&&String(bytes,0,5,Charsets.US_ASCII)=="%PDF-"
private data class CertificatePage(val bitmap:Bitmap,val count:Int,val page:Int)
private fun renderPdf(c:Context,bytes:ByteArray,requested:Int):CertificatePage{
    // The PDF is encrypted at rest; unlink the app-private temporary file immediately
    // after opening a seekable file descriptor for Android's local PDF renderer.
    val temp=File.createTempFile("aidnet_cert_",".pdf",c.cacheDir)
    try{
        temp.writeBytes(bytes)
        val descriptor=ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY)
        temp.delete()
        return try{
            PdfRenderer(descriptor).use{renderer->
                require(renderer.pageCount>0)
                val index=requested.coerceIn(0,renderer.pageCount-1)
                renderer.openPage(index).use{page->
                    val scale=min(1.8,min(1400.0/page.width.coerceAtLeast(1),1800.0/page.height.coerceAtLeast(1)))
                    val bitmap=Bitmap.createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    try{page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)}
                    catch(e:Exception){bitmap.recycle();throw e}
                    CertificatePage(bitmap,renderer.pageCount,index)
                }
            }
        }finally{runCatching{descriptor.close()}}
    }finally{temp.delete()}
}
private suspend fun importCertificate(c:Context,uri:Uri):Boolean=withContext(Dispatchers.IO){
    runCatching{
        val bytes=c.contentResolver.openInputStream(uri)?.use{input->
            ByteArrayOutputStream().use{out->
                val buffer=ByteArray(8192)
                while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=CERT_LIMIT);out.write(buffer,0,n)}
                out.toByteArray()
            }
        }?:error("No file")
        require(bytes.isNotEmpty())
        val stored=if(isPdf(bytes)){
            val sample=renderPdf(c,bytes,0);sample.bitmap.recycle();bytes
        }else{
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            require(bounds.outWidth>0&&bounds.outHeight>0)
            var sample=1
            while(max(bounds.outWidth,bounds.outHeight)/sample>1800)sample*=2
            val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Unsupported image")
            try{ByteArrayOutputStream().use{out->check(bitmap.compress(Bitmap.CompressFormat.JPEG,92,out));out.toByteArray()}}finally{bitmap.recycle()}
        }
        require(stored.size<=CERT_LIMIT)
        encrypt(c,INSURANCE_CERT,stored)
        true
    }.getOrDefault(false)
}
private suspend fun certificatePage(c:Context,page:Int):CertificatePage?=withContext(Dispatchers.IO){
    runCatching{
        val b=decrypt(c,INSURANCE_CERT)?:return@runCatching null
        if(isPdf(b))renderPdf(c,b,page)else BitmapFactory.decodeByteArray(b,0,b.size)?.let{CertificatePage(it,1,0)}
    }.getOrNull()
}

@Composable internal fun InsurancePage(c:RescueController,back:()->Unit)=PersonPage("Health insurance","Private policy and certificate",back){
    SecureRecordScreen(c)
    InsuranceForm(c)
}
@Composable internal fun InsuranceForm(c:RescueController){
    var saved by remember{mutableStateOf(readInsurance(c.activity))}
    var provider by remember{mutableStateOf(saved.provider)}
    var policy by remember{mutableStateOf(saved.policy)}
    var holder by remember{mutableStateOf(saved.holder)}
    var plan by remember{mutableStateOf(saved.plan)}
    var expiry by remember{mutableStateOf(saved.expires)}
    var helpline by remember{mutableStateOf(saved.helpline)}
    var showPolicy by remember{mutableStateOf(false)}
    var cert by remember{mutableStateOf(hasInsuranceCertificate(c.activity))}
    var busy by remember{mutableStateOf(false)}
    var open by remember{mutableStateOf(false)}
    var removeCert by remember{mutableStateOf(false)}
    var removePolicy by remember{mutableStateOf(false)}
    var page by remember{mutableIntStateOf(0)}
    var displayed by remember{mutableStateOf<CertificatePage?>(null)}
    var previewBusy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{
        busy=true
        val ok=importCertificate(c.activity,uri)
        if(ok){cert=true;c.toast("Certificate stored privately")}else c.toast("Could not save. Use a readable PDF or image under 10 MB.")
        busy=false
    }}
    LaunchedEffect(open,page){
        if(open){
            displayed=null;previewBusy=true
            try{displayed=certificatePage(c.activity,page)}finally{previewBusy=false}
        }else displayed=null
    }
    if(saved.provider.isNotBlank()||saved.policy.isNotBlank()||cert)Surface(
        color=Color.White,shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth(),border=BorderStroke(1.dp,Color(0xFFE0E3E5))
    ){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("HEALTH INSURANCE",color=Color(0xFF647078),fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=.9.sp)
            Text(saved.provider.ifBlank{"My insurance"},color=Color(0xFF15191D),fontSize=23.sp,fontWeight=FontWeight.Bold)
            if(saved.plan.isNotBlank())Text(saved.plan,color=Color(0xFF647078),fontSize=13.sp)
            HorizontalDivider(color=Color(0xFFE3E7E9))
            Text("Policy  "+maskNumber(saved.policy),color=Color(0xFF15191D),fontSize=15.sp,fontWeight=FontWeight.Medium)
            Text(if(saved.expires.isBlank())"Expiry not provided"else"Expiry: "+saved.expires,color=Color(0xFF647078),fontSize=12.sp)
            Text(if(cert)"Certificate saved"else"No certificate added",color=Color(0xFF647078),fontSize=12.sp)
        }
    }
    PersonPanel{
        Text("Policy information",fontSize=18.sp,fontWeight=FontWeight.Bold)
        PersonField(provider,{provider=it.take(120)},"Insurance provider")
        PersonField(holder,{holder=it.take(120)},"Policyholder name")
        OutlinedTextField(policy,{policy=it.take(80)},Modifier.fillMaxWidth(),singleLine=true,label={Text("Policy / member number")},visualTransformation=if(showPolicy)VisualTransformation.None else PasswordVisualTransformation(),shape=RoundedCornerShape(13.dp),trailingIcon={TextButton(onClick={showPolicy=!showPolicy}){Text(if(showPolicy)"Hide"else"Show",fontSize=12.sp)}})
        PersonField(plan,{plan=it.take(120)},"Plan / scheme name")
        PersonField(expiry,{expiry=it.take(10)},"Expiry date (YYYY-MM-DD)")
        PersonField(helpline,{helpline=it.take(40)},"Insurer helpline (optional)")
        PersonButton("Save policy details",{
            if(expiry.isNotBlank()&&runCatching{LocalDate.parse(expiry.trim())}.isFailure){c.toast("Enter a date as YYYY-MM-DD or leave blank")}
            else{
                val d=InsuranceInfo(provider.trim(),policy.trim(),holder.trim(),plan.trim(),expiry.trim(),helpline.trim())
                if(saveInsurance(c.activity,d)){saved=d;showPolicy=false;c.toast("Insurance saved privately")}else c.toast("Secure storage unavailable; details not saved")
            }
        })
        if(saved.helpline.isNotBlank()&&validPhone(saved.helpline))OutlinedButton(onClick={c.dial(saved.helpline)},modifier=Modifier.fillMaxWidth()){Text("Call saved insurer")}
        if(saved!=InsuranceInfo())TextButton(onClick={removePolicy=true}){Text("Remove saved policy details")}
    }
    PersonPanel{
        Row(verticalAlignment=Alignment.CenterVertically){Glyph("identity",MaterialTheme.colorScheme.onSurface,25);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text("Insurance certificate",fontSize=17.sp,fontWeight=FontWeight.Bold);PersonMuted(if(cert)"Original saved on this device"else"PDF or photo · max 10 MB")}}
        if(cert)PersonButton("View saved certificate",{page=0;open=true},enabled=!busy)
        OutlinedButton(onClick={picker.launch(arrayOf("application/pdf","image/*"))},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(if(cert)"Replace certificate"else"Add insurance certificate")}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        if(cert)TextButton(onClick={removeCert=true},enabled=!busy){Text("Remove certificate")}
        PersonMuted("Import your genuine existing insurance document. AidNet does not issue or verify insurance or coverage. Policy and certificate are encrypted locally and are not sent to SOS, AI or the internet.")
    }
    if(open)Dialog(onDismissRequest={open=false},properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)){
        Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surface){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){Text("Insurance certificate",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));TextButton(onClick={open=false}){Text("Close")}}
            if(previewBusy)LinearProgressIndicator(Modifier.fillMaxWidth())
            else if(displayed==null)Text("Certificate cannot be opened. Replace with a readable PDF or photo.")
            else{
                val preview=displayed!!
                Box(Modifier.fillMaxWidth().heightIn(max=420.dp).verticalScroll(rememberScrollState()),contentAlignment=Alignment.Center){Image(preview.bitmap.asImageBitmap(),"Certificate page "+(preview.page+1),Modifier.fillMaxWidth(),contentScale=ContentScale.FillWidth)}
                if(preview.count>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={page=preview.page-1},enabled=preview.page>0){Text("Previous")}
                    Text("${preview.page+1} / ${preview.count}",fontSize=12.sp)
                    TextButton(onClick={page=preview.page+1},enabled=preview.page<preview.count-1){Text("Next")}
                }
            }
        }}
    }
    if(removeCert)AlertDialog(onDismissRequest={removeCert=false},title={Text("Remove certificate?")},text={Text("This removes the private AidNet copy. The original file is untouched.")},confirmButton={Button(onClick={AtomicFile(vaultFile(c.activity,INSURANCE_CERT)).delete();cert=false;removeCert=false}){Text("Remove")}},dismissButton={TextButton(onClick={removeCert=false}){Text("Cancel")}})
    if(removePolicy)AlertDialog(onDismissRequest={removePolicy=false},title={Text("Remove policy details?")},text={Text("The uploaded certificate is kept unless you remove it separately.")},confirmButton={Button(onClick={AtomicFile(vaultFile(c.activity,INSURANCE_META)).delete();saved=InsuranceInfo();provider="";policy="";holder="";plan="";expiry="";helpline="";showPolicy=false;removePolicy=false}){Text("Remove")}},dismissButton={TextButton(onClick={removePolicy=false}){Text("Cancel")}})
}
