package com.mindgate.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(val pkg: String, val label: String)

class MainActivity : ComponentActivity() {
    private val serviceOn = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    HomeScreen(
                        prefs = prefs,
                        serviceOn = serviceOn.value,
                        onOpenAccessibility = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        onOpenAppInfo = {
                            startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:$packageName")
                                )
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        serviceOn.value = isServiceEnabled()
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val cn = ComponentName(this, GuardService::class.java)
        return enabled.split(':').any {
            it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
        }
    }
}

fun loadApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

@Composable
fun HomeScreen(
    prefs: Prefs,
    serviceOn: Boolean,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var guarded by remember { mutableStateOf(prefs.guarded) }
    var pause by remember { mutableFloatStateOf(prefs.pauseSeconds.toFloat()) }
    var limit by remember { mutableFloatStateOf(prefs.dailyLimitMin.toFloat()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.Default) { loadApps(ctx) }
    }

    val totalMin = guarded.sumOf { prefs.usedMs(it) } / 60_000L
    val totalOpens = guarded.sumOf { prefs.opens(it) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("MindGate", style = MaterialTheme.typography.headlineLarge)
            Text("Pause before you scroll.", style = MaterialTheme.typography.bodyMedium)
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (serviceOn) {
                        Text("Protection is ON ✓", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Text("Step 1: turn on MindGate", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Open Accessibility settings, find MindGate and switch it on. " +
                                "If the switch is greyed out (Android 13+): open App info, tap the " +
                                "three dots at top right, choose \"Allow restricted settings\", then try again."
                        )
                        Button(onClick = onOpenAccessibility, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Accessibility settings")
                        }
                        OutlinedButton(onClick = onOpenAppInfo, modifier = Modifier.fillMaxWidth()) {
                            Text("Open App info")
                        }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Pause length: ${pause.toInt()} s")
                    Slider(
                        value = pause,
                        onValueChange = { pause = it },
                        onValueChangeFinished = { prefs.pauseSeconds = pause.toInt() },
                        valueRange = 3f..30f,
                        steps = 26
                    )
                    Text(
                        if (limit.toInt() == 0) "Daily limit per app: off"
                        else "Daily limit per app: ${limit.toInt()} min"
                    )
                    Slider(
                        value = limit,
                        onValueChange = { limit = it },
                        onValueChangeFinished = { prefs.dailyLimitMin = limit.toInt() },
                        valueRange = 0f..180f,
                        steps = 11
                    )
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Today", style = MaterialTheme.typography.titleMedium)
                    Text("$totalMin min in guarded apps · $totalOpens opens")
                }
            }
        }

        item { Text("Apps to guard", style = MaterialTheme.typography.titleMedium) }

        items(apps, key = { it.pkg }) { app ->
            AppRow(app, app.pkg in guarded) { on ->
                guarded = if (on) guarded + app.pkg else guarded - app.pkg
                prefs.guarded = guarded
            }
        }
    }
}

@Composable
fun AppRow(app: AppInfo, on: Boolean, onToggle: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val icon = remember(app.pkg) {
        runCatching {
            ctx.packageManager.getApplicationIcon(app.pkg).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(40.dp))
        } else {
            Spacer(Modifier.size(40.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(app.label, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = onToggle)
    }
}
