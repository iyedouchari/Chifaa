package com.example.chifaa

import android.os.Bundle
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.chifaa.data.ApiFailure
import com.example.chifaa.data.ChifaaApi
import com.example.chifaa.ui.theme.CHIFAATheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CHIFAATheme {
            val context = LocalContext.current
            val config = Configuration(LocalConfiguration.current).apply { setLocale(if (Locale.getDefault().language == "ar") Locale.forLanguageTag("ar") else Locale.FRENCH) }
            CompositionLocalProvider(
                androidx.activity.compose.LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalContext provides context.createConfigurationContext(config),
                LocalConfiguration provides config,
                LocalLayoutDirection provides if (config.layoutDirection == 1) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) { com.example.chifaa.navigation.ChifaaApp() }
        } }
    }
}

internal val governorates = listOf("TN-11","TN-12","TN-13","TN-14","TN-21","TN-22","TN-23","TN-31","TN-32","TN-33","TN-34","TN-41","TN-42","TN-43","TN-51","TN-52","TN-53","TN-61","TN-71","TN-72","TN-73","TN-81","TN-82","TN-83")
internal val languages = listOf("Darija", "French", "MSA", "Mixed")

@Composable
internal fun Choice(label: String, codes: List<String>, labels: List<String>, current: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Text(label, style = MaterialTheme.typography.labelLarge)
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(labels.getOrElse(codes.indexOf(current)) { label })
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            codes.forEachIndexed { index, value ->
                DropdownMenuItem(text = { Text(labels[index]) }, onClick = { onSelect(value); expanded = false })
            }
        }
    }
}
