package com.mindgate.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class PauseActivity : ComponentActivity() {
    private var decided = false
    private lateinit var pkg: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra("pkg") ?: run { finish(); return }
        val blocked = intent.getBooleanExtra("blocked", false)
        val prefs = Prefs(this)
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)

        onBackPressedDispatcher.addCallback(this) { leave() }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PauseScreen(
                    label = label,
                    blocked = blocked,
                    pauseSec = prefs.pauseSeconds,
                    opens = prefs.opens(pkg),
                    usedMin = (prefs.usedMs(pkg) / 60_000L).toInt(),
                    limitMin = prefs.dailyLimitMin,
                    onContinue = { proceed(prefs) },
                    onLeave = { leave() }
                )
            }
        }
    }

    private fun proceed(prefs: Prefs) {
        decided = true
        prefs.addOpen(pkg)
        GuardService.instance?.startSession(pkg)
        finish()
    }

    private fun leave() {
        decided = true
        GuardService.instance?.denyAndHome()
        finish()
    }

    override fun onStop() {
        super.onStop()
        if (!decided) finish()
    }
}

@Composable
fun PauseScreen(
    label: String,
    blocked: Boolean,
    pauseSec: Int,
    opens: Int,
    usedMin: Int,
    limitMin: Int,
    onContinue: () -> Unit,
    onLeave: () -> Unit
) {
    var left by remember { mutableIntStateOf(pauseSec) }
    var why by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1000)
            left--
        }
    }
    val transition = rememberInfiniteTransition(label = "breath")
    val scale by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4000, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(Color(0xFF2DD4BF))
        )
        Spacer(Modifier.height(32.dp))

        if (blocked) {
            Text("Daily limit reached", fontSize = 26.sp, color = Color.White)
            Spacer(Modifier.height(12.dp))
            Text(
                "You've used $usedMin of $limitMin min on $label today. See you tomorrow.",
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text("Close") }
        } else {
            Text("Pause. Breathe.", fontSize = 26.sp, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text(
                "You're about to open $label",
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Opened $opens times today · $usedMin min used",
                color = Color(0xFF94A3B8),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = why,
                onValueChange = { why = it },
                label = { Text("Why are you opening it?") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onContinue,
                enabled = left == 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (left > 0) "Wait $left s" else "Continue")
            }
            TextButton(onClick = onLeave) { Text("Not now, take me home") }
        }
    }
}
