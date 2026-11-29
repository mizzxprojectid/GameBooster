package com.example.gameboost

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { BoosterScreen() }
            }
        }
    }
}

@Composable
fun BoosterScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf(emptyList<AppItem>()) }
    var selected by remember { mutableStateOf<AppItem?>(null) }
    var mem by remember { mutableStateOf(Booster.memInfo(ctx)) }
    var dnd by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.Default) { Booster.installedApps(ctx) }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Game Booster", style = MaterialTheme.typography.headlineMedium)

        val used = (mem.totalMb - mem.availMb).toFloat() / mem.totalMb
        Text("RAM terpakai: ${mem.totalMb - mem.availMb} / ${mem.totalMb} MB")
        LinearProgressIndicator(progress = { used }, modifier = Modifier.fillMaxWidth())

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mode Jangan Ganggu saat bermain", Modifier.weight(1f))
            Switch(checked = dnd, onCheckedChange = { dnd = it })
        }

        Text("Pilih game:", style = MaterialTheme.typography.titleMedium)
        LazyColumn(Modifier.weight(1f)) {
            items(apps) { app ->
                Row(
                    Modifier.fillMaxWidth().clickable { selected = app }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selected?.pkg == app.pkg, onClick = { selected = app })
                    Text(app.label)
                }
            }
        }

        if (status.isNotEmpty()) Text(status)

        Button(
            enabled = selected != null && !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val game = selected ?: return@Button
                scope.launch {
                    busy = true
                    if (dnd && !Booster.hasDndAccess(ctx)) {
                        ctx.startActivity(Booster.dndSettingsIntent())
                        status = "Aktifkan izin Do Not Disturb untuk app ini, lalu tekan Boost lagi."
                        busy = false
                        return@launch
                    }
                    val before = Booster.memInfo(ctx).availMb
                    val n = withContext(Dispatchers.Default) { Booster.cleanBackground(ctx, game.pkg) }
                    delay(800)
                    mem = Booster.memInfo(ctx)
                    if (dnd) Booster.setDnd(ctx, true)
                    status = "$n aplikasi dihentikan, RAM bebas ${mem.availMb - before} MB."
                    Booster.launch(ctx, game.pkg)
                    busy = false
                }
            }
        ) { Text(if (busy) "Memproses..." else "Boost & Mainkan") }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { Booster.setDnd(ctx, false); status = "Mode Jangan Ganggu dimatikan." }
        ) { Text("Matikan Jangan Ganggu") }
    }
}
