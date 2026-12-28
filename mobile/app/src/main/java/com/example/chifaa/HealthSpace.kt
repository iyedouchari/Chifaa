package com.example.chifaa

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

private const val decline = "Prefer not to say"
private fun JSONArray?.strings() = List(this?.length() ?: 0) { this!!.getString(it) }

@Composable
internal fun HealthSpace(data: JSONObject, busy: Boolean, openArticles: () -> Unit = {},
                         submit: (String, JSONObject) -> Unit) {
    var page by remember(data) { mutableIntStateOf(2) }
    androidx.activity.compose.BackHandler(enabled=page!=2){ if(!busy)page=2 }
    val localeKey = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    fun options(name: String): Map<String,String> {
        val items = data.optJSONObject("catalogue")?.optJSONArray(name) ?: return emptyMap()
        return buildMap {
            for (i in 0 until items.length()) {
                val item=items.optJSONObject(i) ?: continue
                if(!item.isNull("code") && !item.isNull("fr") && item.optString("fr").isNotBlank())
                    put(item.getString("code"),item.optString(localeKey,item.getString("fr")))
            }
        }
    }
    val effects=remember(data,localeKey){options("effects")}
    val profile=data.getJSONObject("profile")
    val sections=listOf(R.string.journey,R.string.checkin,R.string.history,R.string.fertility_section)
    val colors=MaterialTheme.colorScheme
    Text(stringResource(R.string.space),style=MaterialTheme.typography.headlineSmall)
    Row(Modifier.selectableGroup().fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        for(index in listOf(2,0,3)){
            val selected=page==index
            Surface(modifier=Modifier.selectable(selected,enabled=!busy,role=Role.Tab,onClick={page=index}),
                shape=pill,color=if(selected)colors.primary else blush){
                Text(stringResource(sections[index]),Modifier.padding(horizontal=13.dp,vertical=11.dp),
                    style=MaterialTheme.typography.labelLarge,color=if(selected)colors.onPrimary else colors.primary)
            }
        }
    }
    when(page){
        0 -> Journey(profile,options("phases"),busy){submit("/profile",it)}
        1 -> Checkin(effects,busy){submit("/checkins",it)}
        2 -> {
            History(data.optJSONArray("history"),effects)
            Button({page=1},enabled=!busy,shape=MaterialTheme.shapes.medium,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp)){
                Text("+  ");Text(stringResource(R.string.checkin))
            }
            RoseNote(stringResource(R.string.care_notice))
        }
        3 -> Fertility(profile,busy,openArticles){submit("/profile",it)}
    }
}

@Composable
private fun Fertility(profile:JSONObject,busy:Boolean,openArticles:()->Unit,save:(JSONObject)->Unit){
    val previous=if(profile.isNull("fertility_info_interest"))null else profile.getBoolean("fertility_info_interest")
    var interest by remember(profile){ mutableStateOf(previous) }
    Text(stringResource(R.string.fertility),style=MaterialTheme.typography.titleMedium)
    val answers=stringArrayResource(R.array.options).toList()+stringResource(R.string.skip)
    Column(Modifier.selectableGroup()){
        listOf(true,false,null).forEachIndexed { i,value ->
            Row(Modifier.fillMaxWidth().selectable(interest==value,enabled=!busy,role=Role.RadioButton,
                onClick={interest=value}).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
                RadioButton(selected=interest==value,onClick=null)
                Spacer(Modifier.width(12.dp))
                Text(answers[i])
            }
        }
    }
    Button(enabled=!busy && interest!=previous,onClick={
        val body=JSONObject(profile.toString()).put("fertility_info_interest",interest?:JSONObject.NULL)
        if(body.isNull("treatments"))body.put("treatments",JSONArray())
        save(body)
    }){Text(stringResource(R.string.save))}
    if(previous==true && interest==true)OutlinedButton(enabled=!busy,onClick=openArticles){
        Text(stringResource(R.string.fertility_articles))
    }
}

@Composable
private fun Multi(options: Map<String,String>, selected: List<String>, change: (List<String>) -> Unit) {
    options.forEach { (code, label) ->
        FilterChip(selected = code in selected, label = { Text(label) }, onClick = {
            change(when {
                code in selected -> selected - code
                code == decline -> listOf(code)
                else -> selected - decline + code
            })
        })
    }
}

@Composable
private fun Journey(p: JSONObject, phases: Map<String,String>, busy: Boolean, save: (JSONObject) -> Unit) {
    val fields = remember { mutableStateMapOf<String,String>() }
    val skip = stringResource(R.string.skip)
    var year by remember { mutableStateOf(if (p.isNull("diagnosis_year")) "" else p.getString("diagnosis_year")) }
    var selected by remember { mutableStateOf(p.optJSONArray("treatments").strings()) }
    @Composable fun field(key: String, label: Int, codes: List<String>, labels: List<String>, fallback: String = "") {
        val current = fields[key] ?: if (p.isNull(key)) fallback else p.getString(key)
        Choice(stringResource(label), codes + fallback, labels + skip, current) { fields[key] = it }
    }
    field("cancer_type", R.string.cancer, listOf("Breast","Cervical","Other"), stringArrayResource(R.array.cancers).toList(), decline)
    if (phases.isEmpty()) Text(stringResource(R.string.phase) + " · " + stringResource(R.string.missing))
    else field("care_phase", R.string.phase, phases.keys.toList(), phases.values.toList())
    field("diagnosis_period_band", R.string.period, listOf("<1 yr","1–2 yrs","3–5 yrs",">5 yrs"), stringArrayResource(R.array.periods).toList())
    OutlinedTextField(year, { if (it.length <= 4 && it.all(Char::isDigit)) year = it },
        label = { Text(stringResource(R.string.year)) }, placeholder = { Text(skip) })
    Text(stringResource(R.string.treatments))
    val therapies = listOf("Surgery","Reconstruction","Chemotherapy","Radiotherapy","Hormone therapy","Targeted therapy","Immunotherapy",decline)
    Multi(therapies.zip(stringArrayResource(R.array.therapies).toList() + skip).toMap(), selected) { selected = it }
    field("facility_type", R.string.facility, listOf("Public hospital","Private clinic","Abroad"), stringArrayResource(R.array.facilities).toList(), decline)
    val valid = year.isEmpty() || (year.toIntOrNull() ?: 0) in 1950..Calendar.getInstance().get(Calendar.YEAR)
    if (!valid) Text(stringResource(R.string.error_input))
    Button(enabled = valid && !busy, onClick = {
        val body = JSONObject(p.toString())
        fields.forEach { (key, value) ->
            when {
                value.isEmpty() -> body.remove(key)
                else -> body.put(key, value)
            }
        }
        body.put("diagnosis_year", year.toIntOrNull() ?: JSONObject.NULL)
        save(body.put("treatments", JSONArray(selected)))
    }) { Text(stringResource(R.string.save)) }
}

@Composable
private fun Checkin(effects: Map<String,String>, busy: Boolean, save: (JSONObject) -> Unit) {
    val format = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    } }
    var date by remember { mutableStateOf(format.format(Date())) }
    var selected by remember { mutableStateOf(emptyList<String>()) }
    val valid = runCatching { format.parse(date)!!.let { format.format(it) == date && it <= Date() } }.getOrDefault(false)
    OutlinedTextField(date, { date = it }, isError = !valid, label = { Text(stringResource(R.string.date_label)) })
    Text(stringResource(R.string.effects))
    if (effects.isEmpty()) Text("La liste des effets est indisponible. Si vous enregistrez ce bilan, seule la date sera renseignée.",
        style=MaterialTheme.typography.bodyMedium)
    else if(selected.isEmpty()) Text("Aucun effet sélectionné.",style=MaterialTheme.typography.bodyMedium)
    Multi(effects, selected) { selected = it }
    Button(enabled = !busy && valid, onClick = {
        save(JSONObject().put("date", date).put("effects", JSONArray(selected)))
    }) { Text(stringResource(R.string.save)) }
}

