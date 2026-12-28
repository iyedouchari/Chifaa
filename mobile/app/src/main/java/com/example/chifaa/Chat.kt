package com.example.chifaa

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.chifaa.data.*
import org.json.*

import androidx.compose.ui.Alignment

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Chat(api:ChifaaApi,token:String,run:Runner,busy:Boolean,openSheet:(String)->Unit,directory:()->Unit){
    val ratingStar = remember {
        Path().apply {
            moveTo(12f, 2f)
            lineTo(15f, 8.5f)
            lineTo(22f, 9.4f)
            lineTo(17f, 14.4f)
            lineTo(18.2f, 21.5f)
            lineTo(12f, 18.1f)
            lineTo(5.8f, 21.5f)
            lineTo(7f, 14.4f)
            lineTo(2f, 9.4f)
            lineTo(9f, 8.5f)
            close()
        }
    }
    var chats by remember { mutableStateOf(emptyList<JSONObject>()) }
    var current by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf<()->Unit>({}) }
    fun call(path:String="/chat",body:JSONObject?=null){
        failed=false
        retry={call(path,body)}
        run {
            try {
                val response=api.request(path,when {body==null->"GET";path.endsWith("rating")->"PUT";else->"POST"},body,token)
                chats=response.getJSONArray("items").rows()
                if(path=="/chat"&&body!=null)current=response.getString("session_id")
                if(path.endsWith("/messages")) input=""
            }catch(e:Exception){failed=true;throw e}
        }
    }
    LaunchedEffect(Unit){call()}
    val detail=chats.find { it.getString("session_id")==current }
    RoseNote(stringResource(R.string.care_notice))
    if(detail==null)Text(stringResource(R.string.orientation))
    if(detail==null){
        Button(enabled=!busy,onClick={call("/chat",JSONObject())}){Text(stringResource(R.string.new_chat))}
        if(chats.isEmpty()&&!busy)Text("Commencez une discussion sur vos soins, les services disponibles ou l’utilisation de CHIFAA.")
        chats.forEach { c->
            Card(enabled=!busy,onClick={current=c.getString("session_id")},modifier=Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp)){
                    Text(c.getString("started_at").take(16).replace('T',' '),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    Text(c.getJSONArray("messages").optJSONObject(0)?.optString("message_text")?.take(60)?:stringResource(R.string.new_chat))
                }
            }
        }
    }else{
        fun back(){if(!busy){current="";input="";failed=false}}
        androidx.activity.compose.BackHandler {back()}
        TextButton(enabled=!busy,onClick={back()}){Text(if(androidx.compose.ui.platform.LocalLayoutDirection.current==androidx.compose.ui.unit.LayoutDirection.Rtl)"المحادثات" else "Mes conversations")}
        val messages=detail.getJSONArray("messages").rows()
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
            messages.forEach { m->
                val user=m.getString("sender_role")=="User"
                val distress=m.optBoolean("distress_flag")
                Card(shape=RoundedCornerShape(18.dp,18.dp,if(user)4.dp else 18.dp,if(user)18.dp else 4.dp),
                    modifier=Modifier.widthIn(max=320.dp).align(if(user)Alignment.End else Alignment.Start),
                    colors=CardDefaults.cardColors(containerColor=if(user)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text(if(user)"Vous" else "CHIFAA",style=MaterialTheme.typography.labelLarge,color=if(user)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                        Text((if(m.isNull("message_text")) "" else m.getString("message_text")).ifBlank { stringResource(if(distress)R.string.orientation else R.string.fallback) })
                        if(!user){
                            if(!m.isNull("content_id")){
                                Button(onClick={openSheet(m.getString("content_id"))},enabled=!busy){
                                    Text(if(androidx.compose.ui.platform.LocalLayoutDirection.current==androidx.compose.ui.unit.LayoutDirection.Rtl)"افتحي البطاقة" else "Ouvrir la fiche")
                                }
                            }else TextButton(enabled=!busy,onClick=directory){Text(stringResource(R.string.directory))}
                            val score=m.optInt("user_feedback")
                            FlowRow(verticalArrangement=Arrangement.Center){
                                Text(stringResource(R.string.rate),Modifier.padding(top=12.dp,end=4.dp),style=MaterialTheme.typography.labelMedium)
                                Row {
                                    for(n in 1..5){
                                        IconButton(enabled=!busy,modifier=Modifier.size(40.dp,48.dp).semantics{
                                            contentDescription="Note $n sur 5"
                                            selected=score==n
                                        },onClick={
                                            call("/chat/$current/rating",JSONObject().put("message_id",m.getString("message_id")).put("user_feedback",n))
                                        }){
                                            val color = MaterialTheme.colorScheme.primary
                                            Canvas(Modifier.size(30.dp)) {
                                                val factor = size.width / 24f
                                                withTransform({ scale(factor, factor, Offset.Zero) }) {
                                                    if (n <= score) drawPath(ratingStar, color)
                                                    drawPath(ratingStar, color, style=Stroke(width=1.6f, join=StrokeJoin.Round))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        OutlinedTextField(input,{input=it.take(2000)},modifier=Modifier.fillMaxWidth(),enabled=!busy,label={Text(stringResource(R.string.write))})
        Button(modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),shape=MaterialTheme.shapes.medium,enabled=!busy&&input.isNotBlank(),onClick={call("/chat/$current/messages",JSONObject().put("message_text",input.trim()))}){Text(stringResource(R.string.send))}
    }
    if(failed)Button(enabled=!busy,onClick=retry){Text(stringResource(R.string.retry))}
}
