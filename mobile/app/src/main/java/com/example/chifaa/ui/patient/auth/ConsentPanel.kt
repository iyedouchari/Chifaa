package com.example.chifaa.ui.patient.auth

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.chifaa.R

@Composable
internal fun ConsentPanel(
    renewal:Boolean, busy:Boolean, service:Boolean, health:Boolean, survey:Boolean,
    text:(String)->String, onService:(Boolean)->Unit, onHealth:(Boolean)->Unit,
    onSurvey:(Boolean)->Unit, onContinue:(Boolean)->Unit, onRefuse:()->Unit
){
    Text(androidx.compose.ui.res.stringResource(R.string.permission_heading),style=MaterialTheme.typography.headlineSmall)
    Text(if(renewal)androidx.compose.ui.res.stringResource(R.string.renew_service)
        else androidx.compose.ui.res.stringResource(R.string.permission_hint),
        style=MaterialTheme.typography.bodyMedium)
    ConsentTile(R.string.service_consent,true,service,busy,text("Service use"),
        if(renewal)androidx.compose.ui.res.stringResource(R.string.renew_block) else androidx.compose.ui.res.stringResource(R.string.registration_block),
        if(renewal)androidx.compose.ui.res.stringResource(R.string.renew_done) else androidx.compose.ui.res.stringResource(R.string.signup_allowed),onService)
    if(!renewal){
        ConsentTile(R.string.health_consent,false,health,busy,text("Health data"),
            androidx.compose.ui.res.stringResource(R.string.health_off),
            androidx.compose.ui.res.stringResource(R.string.health_on),onHealth)
        ConsentTile(R.string.survey_consent,false,survey,busy,text("Survey"),
            androidx.compose.ui.res.stringResource(R.string.survey_off),
            androidx.compose.ui.res.stringResource(R.string.survey_on),onSurvey)
    }
    val action=Modifier.fillMaxWidth().heightIn(min=52.dp)
    if(!renewal)Button(enabled=!busy,modifier=action,onClick={onContinue(true)}){
        Text(stringResource(R.string.accept_all))
    }
    OutlinedButton(enabled=!busy&&service,modifier=action,onClick={onContinue(false)}){
        Text(stringResource(if(renewal)R.string.accept else R.string.accept_choices))
    }
    TextButton(enabled=!busy,modifier=Modifier.fillMaxWidth(),onClick=onRefuse){
        Text(androidx.compose.ui.res.stringResource(R.string.reject_service))
    }
}

@Composable
private fun ConsentTile(title:Int,required:Boolean,checked:Boolean,busy:Boolean,details:String,
                         off:String,on:String,change:(Boolean)->Unit){
    val colors=MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val edge by animateColorAsState(if(checked)colors.primary else colors.outlineVariant,label="Bordure")
    val fill by animateColorAsState(if(checked)Color(0xFFFFF0F5) else colors.surface,label="Fond")
    Surface(Modifier.fillMaxWidth().animateContentSize(),shape=RoundedCornerShape(20.dp),
        color=fill,border=BorderStroke(1.dp,edge)){
        Column {
            Column(Modifier.fillMaxWidth().toggleable(checked,enabled=!busy,role=Role.Switch,onValueChange=change)
                .padding(start=16.dp,end=16.dp,top=14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Surface(shape=RoundedCornerShape(50),color=if(required)Color(0xFFFFE2E4) else Color(0xFFDDF4EB)){
                            Text(if(required)androidx.compose.ui.res.stringResource(R.string.required_choice) else androidx.compose.ui.res.stringResource(R.string.optional_choice),
                                Modifier.padding(horizontal=10.dp,vertical=3.dp),
                                color=if(required)Color(0xFF952338) else Color(0xFF15634D),
                                style=MaterialTheme.typography.labelMedium)
                        }
                        Text(stringResource(title),style=MaterialTheme.typography.titleMedium)
                    }
                    Switch(checked=checked,onCheckedChange=null,enabled=!busy)
                }
                Text(if(checked)on else off,style=MaterialTheme.typography.bodyMedium,
                    color=if(checked)colors.primary else colors.onSurfaceVariant)
            }
            TextButton(onClick={expanded=!expanded},modifier=Modifier.padding(horizontal=6.dp)){
                Text(if(expanded)androidx.compose.ui.res.stringResource(R.string.hide_terms) else androidx.compose.ui.res.stringResource(R.string.read_terms))
            }
            AnimatedVisibility(expanded){
                Text(details,Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp),
                    style=MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
