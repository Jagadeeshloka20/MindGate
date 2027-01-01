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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class AppInfo(val pkg: String, val label: String)

data class Stats(
    val week: List<DaySummary>,
    val streak: Int,
    val scrolls: Int,
    val opens: Int,
    val minutes: Long
)

val SOCIAL = setOf(
    "com.instagram.android",
    "com.google.android.youtube",
    "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill",
    "com.facebook.katana",
    "com.snapchat.android",
    "com.twitter.android",
    "com.reddit.frontpage"
)

class MainActivity : ComponentActivity() {
    private val serviceOn = mutableStateOf(false)
    private val refresh = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    HomeScreen(
                        prefs = prefs,
                        serviceOn = serviceOn.value,
                        refreshKey = refresh.intValue,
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
        refresh.intValue = refresh.intValue + 1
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
fun LabeledSlider(
    label: String,
    initial: Int,
    range: IntRange,
    step: Int,
    format: (Int) -> String = { it.toString() },
    onDone: (Int) -> Unit
) {
    var v by remember { mutableFloatStateOf(initial.toFloat()) }
    Text("$label: ${format(v.roundToInt())}")
    Slider(
        value = v,
        onValueChange = { v = it },
        onValueChangeFinished = { onDone(v.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = ((range.last - range.first) / step - 1).coerceAtLeast(0)
    )
}

@Composable
fun WeekChart(days: List<DaySummary>) {
    val max = (days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(30)
    Row(
        Modifier.fillMaxWidth().height(120.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { d ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${d.minutes}", fontSize = 10.sp)
                Box(
                    Modifier
                        .width(24.dp)
                        .height((70f * d.minutes / max).dp.coerceAtLeast(2.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(d.date.dayOfWeek.name.take(1), fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun HomeScreen(
    prefs: Prefs,
    serviceOn: Boolean,
    refreshKey: Int,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var guarded by remember { mutableStateOf(prefs.guarded) }
    var quietOn by remember { mutableStateOf(prefs.quietOn) }
    var showDisclosure by remember { mutableStateOf(false) }

    val stats = remember(refreshKey) {
        Stats(
            week = prefs.lastDays(7),
            streak = prefs.streak(),
            scrolls = prefs.totalScrolls(),
            opens = prefs.totalOpens(),
            minutes = prefs.totalUsedMs() / 60_000L
        )
    }
    val (emoji, mood) = Logic.brainState(stats.scrolls)

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.Default) { loadApps(ctx) }
    }
    val sorted = remember(apps) {
        apps.sortedWith(
            compareByDescending<AppInfo> { it.pkg in SOCIAL }.thenBy { it.label.lowercase() }
        )
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text("Accessibility permission") },
            text = {
                Text(
                    "MindGate uses Android's Accessibility Service to (1) detect which app is open, " +
                        "so it can show a pause screen, and (2) count scroll gestures in the apps you choose. " +
                        "It does not read text, passwords or messages. Everything stays on your phone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosure = false
                    onOpenAccessibility()
                }) { Text("I agree, continue") }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) { Text("Cancel") }
            }
        )
    }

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
                            "Switch MindGate on in Accessibility settings. If the switch is greyed out " +
                                "(Android 13+): open App info, tap the three dots at top right, choose " +
                                "\"Allow restricted settings\", then try again."
                        )
                        Button(onClick = { showDisclosure = true }, modifier = Modifier.fillMaxWidth()) {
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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$emoji $mood", style = MaterialTheme.typography.headlineSmall)
                    Text("${stats.scrolls} scrolls · ${stats.minutes} min · ${stats.opens} opens today")
                    Text("🔥 ${stats.streak}-day streak (days under ${prefs.goalMin} min)")
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Last 7 days (minutes in guarded apps)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    WeekChart(stats.week)
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Limits", style = MaterialTheme.typography.titleMedium)
                    LabeledSlider("First pause", prefs.baseDelaySec, 3..30, 1, { "$it s" }) {
                        prefs.baseDelaySec = it
                    }
                    LabeledSlider("Extra wait per open", prefs.delayStepSec, 0..30, 5, { "+$it s" }) {
                        prefs.delayStepSec = it
                    }
                    LabeledSlider(
                        "Daily time per app", prefs.dailyLimitMin, 0..180, 15,
                        { if (it == 0) "off" else "$it min" }
                    ) { prefs.dailyLimitMin = it }
                    LabeledSlider(
                        "Daily opens per app", prefs.openLimit, 0..30, 1,
                        { if (it == 0) "off" else "$it" }
                    ) { prefs.openLimit = it }
                    LabeledSlider(
                        "Daily scrolls (all apps)", prefs.scrollLimit, 0..300, 25,
                        { if (it == 0) "off" else "$it" }
                    ) { prefs.scrollLimit = it }
                    LabeledSlider("Streak goal (total per day)", prefs.goalMin, 15..240, 15, { "$it min" }) {
                        prefs.goalMin = it
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Sleep & family time", style = MaterialTheme.typography.titleMedium)
                            Text("Guarded apps stay closed during these hours.")
                        }
                        Switch(checked = quietOn, onCheckedChange = {
                            quietOn = it
                            prefs.quietOn = it
                        })
                    }
                    if (quietOn) {
                        LabeledSlider("From", prefs.quietStart, 0..1410, 30, { Logic.formatMinutes(it) }) {
                            prefs.quietStart = it
                        }
                        LabeledSlider("Until", prefs.quietEnd, 0..1410, 30, { Logic.formatMinutes(it) }) {
                            prefs.quietEnd = it
                        }
                    }
                }
            }
        }

        item {
            Text("Apps to guard", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    val found = apps.map { it.pkg }.filter { it in SOCIAL }
                    guarded = guarded + found
                    prefs.guarded = guarded
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Guard my social & video apps") }
        }

        items(sorted, key = { it.pkg }) { app ->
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
