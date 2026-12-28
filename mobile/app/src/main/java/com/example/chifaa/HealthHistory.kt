package com.example.chifaa

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.json.JSONArray

internal data class HealthEntry(val date:String,val labels:List<String>?,val ordinal:Int?){
    val count get()=labels?.size
    val day get()=date.split("-").reversed().joinToString("/")
    val title get()=day+(ordinal?.let{" · Bilan $it"}?:"")
    val total get()=when(val n=count){
        null -> "Nombre indisponible"
        0 -> "0 effet"
        1 -> "1 effet"
        else -> "$n effets"
    }
    val summary get()=when{
        labels==null -> "Données sur les effets indisponibles."
        labels.isEmpty() -> "Aucun effet enregistré (sélection vide)."
        else -> labels.joinToString(" · ")
    }
}

internal fun healthEntries(history:JSONArray, catalog:Map<String,String>):List<HealthEntry>{
    val entries=List(history.length()){history.getJSONObject(it)}.sortedBy{it.getString("date")}
    val totals=entries.groupingBy{it.getString("date")}.eachCount()
    val seen=mutableMapOf<String,Int>()
    return entries.map { entry ->
        val date=entry.getString("date")
        val index=(seen[date]?:0)+1
        seen[date]=index
        val labels=entry.optJSONArray("effects")?.let { values ->
            val codes=List(values.length()){values.opt(it) as? String}
            if(codes.any{it.isNullOrBlank()}) null
            else codes.filterNotNull().map { catalog[it] ?: "Libellé indisponible (code $it)" }
        }
        HealthEntry(date,labels,index.takeIf{totals.getValue(date)>1})
    }
}

@Composable
internal fun History(history:JSONArray?,effects:Map<String,String>){
    if(history==null){ Text("Historique indisponible.");return }
    val entries=remember(history,effects){healthEntries(history,effects)}
    if(entries.isEmpty()){Text(stringResource(R.string.empty_history));return}
    var detail by remember(entries){mutableStateOf<HealthEntry?>(null)}
    val colors=MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(),shape=panelShape,elevation=CardDefaults.cardElevation(3.dp),colors=CardDefaults.cardColors(containerColor=colors.surface)){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(stringResource(R.string.chart),style=MaterialTheme.typography.titleMedium)
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(12.dp).background(colors.primary,RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(8.dp))
                Text("Nombre d’effets déclarés par bilan",style=MaterialTheme.typography.bodySmall)
            }
            val max=entries.mapNotNull{it.count}.maxOrNull()
            if(max==null)Text("Aucune valeur disponible pour le graphique.")
            else {
                val state=rememberLazyListState()
                LaunchedEffect(entries){state.scrollToItem(entries.lastIndex.coerceAtMost(6))}
                LazyRow(Modifier.fillMaxWidth(),state=state,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    items(entries.takeLast(7)){e->
                        val count=e.count
                        Column(Modifier.widthIn(min=64.dp).clickable {detail=e}
                            .semantics(mergeDescendants=true){contentDescription=e.title+", "+e.total}
                            .padding(horizontal=4.dp,vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Column(Modifier.height(124.dp),verticalArrangement=Arrangement.Bottom,
                                horizontalAlignment=Alignment.CenterHorizontally){
                                Text(count?.toString()?:"N/D",color=if(count==null)colors.onSurfaceVariant else colors.primary,
                                    style=MaterialTheme.typography.titleMedium)
                                if(count!=null && count>0)
                                    Box(Modifier.width(26.dp).height((86f*count/max.coerceAtLeast(1)).dp)
                                        .background(colors.primary,RoundedCornerShape(topStart=6.dp,topEnd=6.dp)))
                            }
                            Box(Modifier.width(80.dp).height(1.dp).background(colors.outlineVariant))
                            Spacer(Modifier.height(6.dp))
                            Text(e.day.take(5),style=MaterialTheme.typography.labelMedium)
                            e.ordinal?.let{Text("Bilan $it",style=MaterialTheme.typography.labelSmall)}
                        }
                    }
                }
                if(state.canScrollBackward||state.canScrollForward)
                    Text("Faites défiler les dates horizontalement.",style=MaterialTheme.typography.bodySmall)
                if(entries.any{it.count==null})Text("N/D = données indisponibles",style=MaterialTheme.typography.bodySmall)
            }
        }
    }
    Text("Mes bilans",style=MaterialTheme.typography.titleMedium)
    for(e in entries.asReversed()){
        OutlinedCard(onClick={detail=e},modifier=Modifier.fillMaxWidth(),
            colors=CardDefaults.outlinedCardColors(containerColor=colors.surface)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(e.title,style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold)
                Surface(color=colors.primaryContainer,shape=RoundedCornerShape(20.dp)){
                    Text(e.total,Modifier.padding(horizontal=10.dp,vertical=4.dp),style=MaterialTheme.typography.labelLarge)
                }
                Text(e.summary,style=MaterialTheme.typography.bodyMedium)
                Text("Voir le détail",style=MaterialTheme.typography.labelLarge,color=colors.primary)
            }
        }
    }
    detail?.let { e ->
        AlertDialog(onDismissRequest={detail=null},title={Text("Détail du bilan")},
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(e.title,style=MaterialTheme.typography.titleMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(e.total)
                    if(e.labels.isNullOrEmpty())Text(e.summary)
                    else e.labels.forEach { Text("• $it") }
                }
            },confirmButton={TextButton({detail=null}){Text("Fermer")}})
    }
}
