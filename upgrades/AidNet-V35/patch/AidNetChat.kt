package com.rescuelink.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val chatRed=Color(0xFFEF253D)
internal data class AidReply(val text:String,val topic:String?=null,val urgent:Boolean=false,val source:String?=null)
private data class ChatLine(val user:Boolean,val reply:AidReply)
private val urgentWords = Regex("\\b(chest pain|chest pressure|cannot breathe|can't breathe|can’t breathe|struggling to breathe|trouble breathing|difficulty breathing|not breathing|unconscious|passed out|fainted|seizure|stroke|face droop|slurred speech|one[- ]sided weakness|sudden severe headache|worst headache|heavy bleeding|uncontrolled bleeding|bleeding won't stop|bleeding won’t stop|deep wound|embedded object|poisoning|poisoned|overdose|snake bite|snakebite|chemical burn|electrical burn|suicid\\w*|kill myself|hurt myself)\\b",RegexOption.IGNORE_CASE)
private val aidTopics=linkedMapOf(
    "dizzy" to Regex("\\b(dizzy|dizziness|lightheaded|light[- ]headed|vertigo)\\b"),
    "headache" to Regex("\\b(headache|headaches|head hurts|head pain)\\b"),
    "fever" to Regex("\\b(fever|feeling hot|high temperature)\\b"),
    "nausea" to Regex("\\b(nausea|nauseous|vomit\\w*|feeling sick)\\b"),
    "cut" to Regex("\\b(cut|cuts|scrape|scrapes|wound|wounds|bleed\\w*)\\b"),
    "burn" to Regex("\\b(burn|burns|burned|burnt|scald\\w*)\\b"),
    "bite" to Regex("\\b(bite|bites|bitten)\\b")
)
internal fun aidNetReply(raw:String,previous:String?):AidReply {
    val q=raw.trim().lowercase(Locale.ROOT)
    if(urgentWords.containsMatchIn(q))return AidReply(
        "This could need urgent medical help. If any of those warning signs are happening now, call 112 in India (or your local emergency number). Ask someone nearby to stay with you. Do not drive yourself or wait for this chat. Follow emergency-service instructions.",urgent=true)
    if(q.contains("emergency")&&(q.contains("number")||q.contains("call")||q.contains("sos")))return AidReply("In India, dial 112 for emergency assistance. AidNet can open the dialer, and SOS can prepare messages for your saved trusted contacts. The emergency services—not this assistant—coordinate the response.",urgent=true)
    if(q.contains("sos")||q.contains("emergency contact")||q.contains("trusted contact"))return AidReply("Open Home and tap SOS to activate a confirmed emergency session. Save trusted contacts in Safety. If you explicitly enable automatic SMS, AidNet submits messages using your phone and carrier. Otherwise, use the message and call buttons.")
    if(q.contains("offline map")||q.contains("direction")||q.contains("navigation")||q.contains("nearby hospital"))return AidReply("Open Explore, search or tap a destination and use Directions. Choose your GPS position or a start pin. The offline world view contains cities; detailed offline routes need previously downloaded connected road data. You can open Google Maps as a fallback when online.")
    if(q.contains("profile")||q.contains("medical id")||q.contains("aadhaar")||q.contains("abha"))return AidReply("Tap the profile icon on Home to save your personal information. Your first-name initial appears if you don't add a photo. Safety → Medical ID opens your private personal health card. Aadhaar and ABHA imports are optional, not official records issued by AidNet.")
    if(q.contains("heart rate")||q.contains("heartbeat")||q.contains("spo2")||q.contains("oxygen saturation")||q.contains("blood pressure")||q.contains("blood sugar"))return AidReply("Heart rate measures how often your heart beats. SpO₂ estimates blood oxygen saturation. Blood pressure measures the force of blood against artery walls, and blood sugar refers to glucose in the blood. These readings need context and reliable equipment. A smartwatch reading alone cannot establish a diagnosis. Use Activity to view supported sensor data, and ask a clinician about concerning readings.")
    if(q.contains("medicine")||q.contains("tablet")||q.contains("medication")||q.contains("dose")||q.contains("pill"))return AidReply("I can't choose a medicine or dose for you. A pharmacist or clinician can check whether a medicine is suitable for your age, symptoms, allergies, medical conditions, pregnancy status and other medicines. For serious or unexplained symptoms, get medical advice instead of taking a tablet to mask them.",previous,source=previous?.let{guides[it]?.source})
    val matches=aidTopics.filterValues{it.containsMatchIn(q)}.keys
    val topic=matches.singleOrNull()
    if(matches.size>1)return AidReply("You mentioned several symptoms. I can't determine their cause or seriousness. Which symptom is the main concern? If symptoms are severe or getting worse, seek medical help rather than waiting.",previous)
    if(topic!=null){
        val guide=guides.getValue(topic)
        return AidReply("I'm sorry you're dealing with that. For general ${guide.label.lowercase(Locale.ROOT)} first aid:\n\n"+guide.advice.joinToString("\n\n"){"• "+it}+"\n\n"+guide.followUp+"\n\nThis is a guide match, not a diagnosis.",topic,source=guide.source)
    }
    val prior=previous?.let{guides[it]}
    if(prior!=null && Regex("\\b(doctor|hospital|urgent|when|serious|worse|next|more|safe|again|help)\\b").containsMatchIn(q)){
        return AidReply(prior.followUp+"\n\nI can't confirm that this is safe. If you're unsure, seek advice from a qualified clinician.",previous,source=prior.source)
    }
    if(q in setOf("hi","hello","hey","hii","hy","good morning","good evening","who are you","what can you do","how are you","how are u") || Regex("^(hi|hii|hello|hey)( bro| brother| aidnet)?[!. ]*$").matches(q))return AidReply("Hi! I'm the AidNet offline help assistant. I can explain basic first aid for cuts, burns, bites, dizziness, headaches, fever and nausea, or help you use SOS, maps and Medical ID. What would you like help with?")
    if(q.contains("thank"))return AidReply("You're welcome. Stay safe. If you're worried about a symptom, seek appropriate medical care.",previous)
    return AidReply("I don't have enough information to answer that reliably. Tell me the main symptom or ask about SOS, maps or Medical ID. I can provide basic first-aid information, but I cannot diagnose or prescribe. Seek urgent help if symptoms are serious or worsening.",previous)
}

@Composable
internal fun AidNetChat(c:RescueController,guidePage:()->Unit,nearby:()->Unit,contacts:()->Unit){
    val opening=remember { ChatLine(false,AidReply("Hi, I'm AidNet. How can I help you today?\n\nAsk a basic first-aid question or ask how to use your safety tools.")) }
    val lines=remember{mutableStateListOf(opening)}
    var draft by remember{mutableStateOf("")}
    var lastTopic by remember{mutableStateOf<String?>(null)}
    val listState=rememberLazyListState()
    val keyboard=LocalSoftwareKeyboardController.current
    fun send(value:String){
        val message=value.trim().take(600)
        if(message.isBlank())return
        val reply=aidNetReply(message,lastTopic)
        if(reply.topic!=null)lastTopic=reply.topic
        if(reply.urgent)lastTopic=null
        lines.add(ChatLine(true,AidReply(message)));lines.add(ChatLine(false,reply))
        if(lines.size>81){lines.removeAt(1);lines.removeAt(1)}
        draft=""
    }
    LaunchedEffect(lines.size,lines.lastOrNull()){listState.animateScrollToItem((lines.size-1).coerceAtLeast(0))}
    val theme=MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=15.dp,vertical=8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Image(painterResource(R.drawable.rescuelink_logo),"AidNet logo",Modifier.size(42.dp))
            Column(Modifier.weight(1f)){
                Text("Help AI",fontSize=24.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.6).sp)
                Text("Offline assistant · On this device",fontSize=11.sp,color=theme.onSurfaceVariant)
            }
            TextButton(onClick={lines.clear();lines.add(opening);lastTopic=null;draft=""}){Text("New chat")}
        }
        Text("Rule-based first aid, not a clinician. It may miss danger signs.",fontSize=11.sp,color=theme.onSurfaceVariant,modifier=Modifier.padding(bottom=8.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(onClick={c.dial()},modifier=Modifier.weight(1f).heightIn(min=46.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=chatRed,contentColor=Color.White)){Text("Emergency · 112",fontSize=12.sp,fontWeight=FontWeight.Bold)}
            OutlinedButton(onClick=guidePage,modifier=Modifier.weight(1f).heightIn(min=46.dp),shape=RoundedCornerShape(14.dp)){Text("Guides & photo",fontSize=12.sp)}
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(top=10.dp),state=listState,verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=10.dp)){
            items(lines){line->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=if(line.user)Arrangement.End else Arrangement.Start,verticalAlignment=Alignment.Top){
                    if(!line.user)Image(painterResource(R.drawable.rescuelink_logo),"AidNet",Modifier.size(28.dp).padding(end=5.dp))
                    Surface(
                        modifier=Modifier.widthIn(max=310.dp),
                        shape=RoundedCornerShape(topStart=if(line.user)17.dp else 4.dp,topEnd=if(line.user)4.dp else 17.dp,bottomStart=17.dp,bottomEnd=17.dp),
                        color=if(line.user)theme.primary else theme.surface,
                        contentColor=if(line.user)theme.onPrimary else theme.onSurface,
                        border=if(line.reply.urgent)BorderStroke(1.dp,chatRed)else null
                    ){
                        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            if(!line.user)Text(if(line.reply.urgent)"Urgent guidance" else "AidNet",fontSize=11.sp,fontWeight=FontWeight.Bold,color=if(line.reply.urgent)chatRed else theme.onSurfaceVariant)
                            Text(line.reply.text,fontSize=14.sp,lineHeight=20.sp)
                            if(line.reply.urgent){
                                TextButton(onClick={c.dial()}){Text("Open emergency dialer",color=chatRed,fontWeight=FontWeight.Bold)}
                                TextButton(onClick=nearby){Text("Find hospitals")}
                                TextButton(onClick=contacts){Text("Contact someone I trust")}
                            }
                            line.reply.source?.let{url->TextButton(onClick={c.open(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}){Text("Read NHS guidance",fontSize=12.sp)}}
                        }
                    }
                }
            }
        }
        if(lines.size<=3)Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("I feel dizzy","I have a cut","I have a fever","How does SOS work?").forEach{question->
                OutlinedButton(onClick={send(question)},contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp)){Text(question,fontSize=11.sp)}
            }
        }
        HorizontalDivider(color=theme.outline.copy(alpha=.5f))
        Row(Modifier.fillMaxWidth().padding(top=8.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
            OutlinedTextField(draft,{draft=it.take(600)},Modifier.weight(1f),placeholder={Text("Ask AidNet…",fontSize=13.sp)},shape=RoundedCornerShape(23.dp),maxLines=3,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send),keyboardActions=KeyboardActions(onSend={send(draft);keyboard?.hide()}))
            Button(onClick={send(draft);keyboard?.hide()},enabled=draft.isNotBlank(),shape=CircleShape,contentPadding=PaddingValues(0.dp),modifier=Modifier.size(50.dp)){Text("↑",fontSize=26.sp,fontWeight=FontWeight.Bold)}
        }
    }
}
