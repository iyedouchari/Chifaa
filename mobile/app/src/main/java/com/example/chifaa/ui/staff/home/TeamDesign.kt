package com.example.chifaa.ui.staff.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chifaa.R

private val berry = Color(0xFF971749)
private val teal = Color(0xFF116862)
private val indigo = Color(0xFF504998)
private val copper = Color(0xFF954417)

internal fun teamColor(key: String) = when (key) {
    "data", "deletions", "directory" -> teal
    "clinical", "reviews" -> indigo
    "safety" -> copper
    else -> berry
}

private val descriptions = mapOf(
    "knowledge" to "Préparer les fiches, citer les sources et suivre les révisions.",
    "directory" to "Mettre à jour les services et vérifier les coordonnées.",
    "reviews" to "Évaluer les réponses pédagogiques du compagnon.",
    "deletions" to "Vérifier les consentements et clôturer les demandes de suppression.",
    "safety" to "Attribuer les alertes par gravité et suivre leur résolution."
)

@Composable
internal fun TeamHeader(title: String, caption: String, color: Color) {
    Box(Modifier.fillMaxWidth().background(
        Brush.horizontalGradient(listOf(color, color.copy(alpha=.82f))),
        RoundedCornerShape(24.dp,24.dp,48.dp,24.dp)
    )) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width, size.height * .85f)
            for (radius in listOf(36, 58, 80)) {
                drawCircle(Color.White.copy(alpha=.13f), radius.dp.toPx(), center, style=Stroke(2.dp.toPx()))
            }
        }
        Column(Modifier.padding(20.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("CHIFAA   /   ÉQUIPE", color=Color.White, fontSize=11.sp, letterSpacing=2.sp, fontWeight=FontWeight.Bold)
            Text(title, style=MaterialTheme.typography.headlineSmall, color=Color.White, fontWeight=FontWeight.Bold)
            Text(caption, style=MaterialTheme.typography.bodyMedium, color=Color.White)
        }
    }
}

@Composable
internal fun TeamModule(key: String, role: String, open: () -> Unit) {
    val icon = when (key) {
        "knowledge" -> R.drawable.ic_library
        "directory" -> R.drawable.ic_directory
        "safety" -> R.drawable.ic_heart
        "reviews" -> R.drawable.ic_chat
        else -> R.drawable.ic_privacy
    }
    val color = teamColor(key)
    ElevatedCard(onClick=open, modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(22.dp),
        colors=CardDefaults.elevatedCardColors(containerColor=Color.White)) {
        Row(Modifier.padding(16.dp), verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(icon), null,
                Modifier.size(46.dp).background(color.copy(alpha=.09f),CircleShape).padding(11.dp), tint=color)
            Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(titles.getValue(key), style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
                Text(if (key=="knowledge" && role=="clinical") "Relire les sources, approuver ou retirer les fiches."
                    else descriptions.getValue(key), style=MaterialTheme.typography.bodySmall, color=Color(0xFF695F6A))
            }
            Text("›", color=color, fontSize=26.sp)
        }
    }
}

@Composable
internal fun StatusLabel(label: String, urgent: Boolean = false) {
    val tone = if (urgent) Color(0xFFAA2544) else MaterialTheme.colorScheme.primary
    Surface(color=tone.copy(alpha=.09f), contentColor=tone, shape=RoundedCornerShape(12.dp)) {
        Text(label, Modifier.padding(horizontal=10.dp, vertical=5.dp), style=MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun DetailLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(3.dp)) {
        Text(label, style=MaterialTheme.typography.labelMedium, color=MaterialTheme.colorScheme.primary)
        Text(value, style=MaterialTheme.typography.bodyMedium)
    }
}
