package id.mizzxproject.gameboost

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crash = getSharedPreferences("crash", MODE_PRIVATE)
        val trace = crash.getString("trace", null)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    if (trace != null) CrashScreen(trace) { crash.edit().clear().apply(); recreate() }
                    else App()
                }
            }
        }
    }
}

@Composable
fun CrashScreen(trace: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Aplikasi sempat crash", style = MaterialTheme.typography.titleLarge)
        Text("Screenshot layar ini dan kirim ke developer (mizzxproject.id).")
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Hapus laporan & coba lagi") }
        SelectionContainer { Text(trace.take(3500), fontSize = 10.sp) }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var tab by remember { mutableIntStateOf(0) }
    var apps by remember { mutableStateOf(emptyList<AppItem>()) }
    var favs by remember { mutableStateOf(store.games) }
    var selected by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { apps = withContext(Dispatchers.Default) { Booster.installedApps(ctx) } }

    Scaffold(bottomBar = {
        NavigationBar {
            listOf("⚡" to "Boost", "🎮" to "Game", "ℹ" to "Info").forEachIndexed { i, (ic, name) ->
                NavigationBarItem(
                    selected = tab == i, onClick = { tab = i },
                    icon = { Text(ic) }, label = { Text(name) }
                )
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> BoostTab(store, apps, favs, selected) { selected = it }
                1 -> GameTab(apps, favs) { pkg ->
                    store.toggleGame(pkg)
                    favs = store.games
                    if (pkg !in favs && selected == pkg) selected = null
                }
                else -> InfoTab(store)
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, ratio: Float) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value)
            LinearProgressIndicator(progress = { ratio.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun BoostTab(
    store: Store, apps: List<AppItem>, favs: Set<String>,
    selected: String?, onSelect: (String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf(Booster.stats(ctx)) }
    var cleanRam by remember { mutableStateOf(store.cleanRam) }
    var dnd by remember { mutableStateOf(store.dnd) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { while (true) { st = Booster.stats(ctx); delay(2000) } }

    fun runBoost(launchGame: Boolean) {
        val game = selected
        if (launchGame && game == null) return
        scope.launch {
            busy = true
            if (dnd && !Booster.hasDndAccess(ctx)) {
                ctx.startActivity(Booster.dndSettingsIntent())
                status = "Beri izin Jangan Ganggu untuk app ini, lalu tekan Boost lagi."
                busy = false
                return@launch
            }
            val before = Booster.stats(ctx).ramUsedMb
            var n = 0
            if (cleanRam) {
                n = withContext(Dispatchers.Default) { Booster.cleanBackground(ctx, game) }
                delay(800)
            }
            st = Booster.stats(ctx)
            val freed = maxOf(0L, before - st.ramUsedMb)
            if (dnd) Booster.setDnd(ctx, true)
            store.addBoost(n, freed.toInt())
            status = "$n aplikasi dihentikan, RAM bebas $freed MB."
            if (launchGame && game != null) Booster.launch(ctx, game)
            busy = false
        }
    }

    val favApps = apps.filter { it.pkg in favs }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Game Booster", style = MaterialTheme.typography.headlineMedium)
        Text("by mizzxproject.id", style = MaterialTheme.typography.labelMedium)

        StatCard("RAM", "${st.ramUsedMb} / ${st.ramTotalMb} MB", st.ramUsedMb.toFloat() / st.ramTotalMb)
        StatCard(
            "Penyimpanan", "%.1f / %.1f GB".format(st.storUsedGb, st.storTotalGb),
            st.storUsedGb / st.storTotalGb
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Baterai ${st.battPct}%" + if (st.charging) " (mengisi)" else "")
                Text("Suhu ${st.tempC}°C")
                if (st.tempC >= 40f) {
                    Text("⚠ Suhu tinggi, istirahatkan HP sebentar.", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        ToggleRow("Bersihkan RAM", cleanRam) { cleanRam = it; store.cleanRam = it }
        ToggleRow("Mode Jangan Ganggu", dnd) { dnd = it; store.dnd = it }

        Text("Game favorit", style = MaterialTheme.typography.titleMedium)
        if (favApps.isEmpty()) Text("Belum ada game. Tambahkan di tab Game.")
        favApps.forEach { app ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(app.pkg) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected == app.pkg, onClick = { onSelect(app.pkg) })
                Text(app.label)
            }
        }

        Button(
            enabled = selected != null && !busy, modifier = Modifier.fillMaxWidth(),
            onClick = { runBoost(true) }
        ) { Text(if (busy) "Memproses..." else "Boost & Mainkan") }

        OutlinedButton(
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
            onClick = { runBoost(false) }
        ) { Text("Boost saja") }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { Booster.setDnd(ctx, false); status = "Jangan Ganggu dimatikan." }
        ) { Text("Matikan Jangan Ganggu") }

        if (status.isNotEmpty()) Text(status)
    }
}

@Composable
fun GameTab(apps: List<AppItem>, favs: Set<String>, onToggle: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pilih game kamu", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            label = { Text("Cari aplikasi") }, modifier = Modifier.fillMaxWidth()
        )
        LazyColumn {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                Row(
                    Modifier.fillMaxWidth().clickable { onToggle(a.pkg) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = a.pkg in favs, onCheckedChange = { onToggle(a.pkg) })
                    Text(a.label)
                }
            }
        }
    }
}

@Composable
fun InfoTab(store: Store) {
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Statistik", style = MaterialTheme.typography.titleLarge)
        Text("Total boost: ${store.boostCount}")
        Text("Aplikasi dihentikan: ${store.totalKilled}")
        Text("RAM dibebaskan (boost terakhir): ${store.lastFreed} MB")
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Tentang", style = MaterialTheme.typography.titleLarge)
        Text("Game Booster v1.1")
        Text("Developer: mizzxproject.id")
        Text(
            "Catatan: Android membatasi aplikasi pihak ketiga, jadi efek boost bersifat " +
                "membersihkan proses latar belakang dan menenangkan notifikasi, bukan overclock.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
