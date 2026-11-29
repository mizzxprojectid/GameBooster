package id.mizzxproject.gameboost

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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

    val tele = remember { TeleHistory() }
    var autos by remember { mutableStateOf(store.autoGames) }
    LaunchedEffect(Unit) { while (true) { tele.push(ctx); delay(1000) } }
    val titles = listOf("Beranda", "Telemetri", "Boost", "Display", "Konsol", "Game", "Aplikasi", "Info")

    Scaffold(topBar = {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            titles.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> DashTab()
                1 -> TeleTab(tele)
                2 -> BoostTab(store, apps, favs, selected) { selected = it }
                3 -> DisplayTab()
                4 -> ConsoleTab(store)
                5 -> GameTab(apps, favs, autos, onToggle = { pkg ->
                    store.toggleGame(pkg)
                    favs = store.games
                    autos = store.autoGames
                    if (pkg !in favs && selected == pkg) selected = null
                }, onAuto = { pkg ->
                    store.toggleAuto(pkg)
                    autos = store.autoGames
                })
                6 -> AppsTab(apps)
                else -> InfoTab(store)
            }
        }
    }
}

@Composable
fun Header() {
    Column {
        Text("Performance Control", style = MaterialTheme.typography.headlineMedium)
        Text("mizzxproject.id", style = MaterialTheme.typography.labelMedium)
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
fun InfoCard(title: String, lines: List<String>, warn: String? = null) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            lines.forEach { Text(it) }
            if (warn != null) Text(warn, color = MaterialTheme.colorScheme.error)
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

// ---------------------------------------------------------------- BERANDA
@Composable
fun DashTab() {
    val ctx = LocalContext.current
    var st by remember { mutableStateOf(Booster.stats(ctx)) }
    var freqs by remember { mutableStateOf(Booster.cpuFreqsMhz()) }
    LaunchedEffect(Unit) {
        while (true) { st = Booster.stats(ctx); freqs = Booster.cpuFreqsMhz(); delay(2000) }
    }
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Header()
        InfoCard("Perangkat", listOf(
            "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Chipset: ${Booster.chipset()}",
            "Arsitektur: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "-"}"
        ))
        InfoCard("CPU (${freqs.size} core)", freqs.mapIndexed { i, f ->
            "Core $i: ${if (f > 0) "$f MHz" else "N/A"}"
        })
        StatCard("RAM", "${st.ramUsedMb} / ${st.ramTotalMb} MB", st.ramUsedMb.toFloat() / st.ramTotalMb)
        StatCard(
            "Penyimpanan", "%.1f / %.1f GB".format(st.storUsedGb, st.storTotalGb),
            st.storUsedGb / st.storTotalGb
        )
        InfoCard(
            "Baterai",
            listOf(
                "Level: ${st.battPct}%" + if (st.charging) " (mengisi)" else "",
                "Suhu: ${st.tempC}°C",
                "Tegangan: ${st.voltageMv} mV",
                "Arus: ${st.currentMa} mA",
                "Kesehatan: ${st.health}",
                "Teknologi: ${st.tech}"
            ),
            warn = if (st.tempC >= 40f) "⚠ Suhu tinggi, istirahatkan HP sebentar." else null
        )
    }
}

// ---------------------------------------------------------------- BOOST
@Composable
fun BoostTab(
    store: Store, apps: List<AppItem>, favs: Set<String>,
    selected: String?, onSelect: (String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cleanRam by remember { mutableStateOf(store.cleanRam) }
    var dnd by remember { mutableStateOf(store.dnd) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var bright by remember { mutableFloatStateOf(50f) }

    fun safe(block: () -> Unit) {
        try { block() } catch (e: Exception) { status = "Tidak didukung di perangkat ini." }
    }

    fun runBoost(launchGame: Boolean) {
        val game = selected
        if (launchGame && game == null) return
        scope.launch {
            busy = true
            if (dnd && !Booster.hasDndAccess(ctx)) {
                safe { ctx.startActivity(Booster.dndSettingsIntent()) }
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
            val freed = maxOf(0L, before - Booster.stats(ctx).ramUsedMb)
            if (dnd) Booster.setDnd(ctx, true)
            store.addBoost(n, freed.toInt())
            status = "$n aplikasi dihentikan, RAM bebas $freed MB."
            if (launchGame && game != null) Booster.launch(ctx, game)
            busy = false
        }
    }

    fun profile(name: String) {
        scope.launch {
            busy = true
            status = withContext(Dispatchers.Default) { Booster.applyProfile(ctx, name, selected) }
            busy = false
        }
    }

    val favApps = apps.filter { it.pkg in favs }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Profil Performa", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { profile("gaming") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Gaming") }
            OutlinedButton(onClick = { profile("balanced") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Seimbang") }
            OutlinedButton(onClick = { profile("saver") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Hemat") }
        }

        HorizontalDivider()
        Text("Boost Game", style = MaterialTheme.typography.titleMedium)
        ToggleRow("Bersihkan RAM", cleanRam) { cleanRam = it; store.cleanRam = it }
        ToggleRow("Mode Jangan Ganggu", dnd) { dnd = it; store.dnd = it }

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
        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { runBoost(false) }) {
            Text("Boost saja")
        }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { Booster.setDnd(ctx, false); status = "Jangan Ganggu dimatikan." }
        ) { Text("Matikan Jangan Ganggu") }

        HorizontalDivider()
        Text("Alat", style = MaterialTheme.typography.titleMedium)
        Text("Kecerahan layar: ${bright.toInt()}%")
        Slider(
            value = bright, onValueChange = { bright = it }, valueRange = 5f..100f,
            onValueChangeFinished = {
                if (Booster.canWriteSettings(ctx)) Booster.setBrightness(ctx, bright.toInt())
                else {
                    safe { ctx.startActivity(Booster.writeSettingsIntent(ctx)) }
                    status = "Izinkan 'Ubah pengaturan sistem', lalu geser lagi."
                }
            }
        )
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (Booster.canWriteSettings(ctx)) { Booster.setAutoBrightness(ctx); status = "Kecerahan otomatis aktif." }
                else safe { ctx.startActivity(Booster.writeSettingsIntent(ctx)) }
            }
        ) { Text("Kecerahan otomatis") }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { safe { ctx.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            ) { Text("Hemat baterai", fontSize = 12.sp) }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { safe { ctx.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            ) { Text("Penyimpanan", fontSize = 12.sp) }
        }

        if (status.isNotEmpty()) Text(status)
    }
}

// ---------------------------------------------------------------- GAME
@Composable
fun GameTab(
    apps: List<AppItem>, favs: Set<String>, autos: Set<String>,
    onToggle: (String) -> Unit, onAuto: (String) -> Unit
) {
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pilih game kamu", style = MaterialTheme.typography.titleLarge)
        Text(
            "Centang untuk favorit. Aktifkan 'Auto' agar mode gaming otomatis jalan saat game dibuka.",
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            label = { Text("Cari aplikasi") }, modifier = Modifier.fillMaxWidth()
        )
        LazyColumn {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = a.pkg in favs, onCheckedChange = { onToggle(a.pkg) })
                    Text(a.label, Modifier.weight(1f))
                    if (a.pkg in favs) {
                        Text("Auto", fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = a.pkg in autos, onCheckedChange = { onAuto(a.pkg) })
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- APLIKASI
@Composable
fun AppsTab(apps: List<AppItem>) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Manajer Aplikasi", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true,
            label = { Text("Cari aplikasi") }, modifier = Modifier.fillMaxWidth()
        )
        if (msg.isNotEmpty()) Text(msg, style = MaterialTheme.typography.bodySmall)
        LazyColumn {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.label, Modifier.weight(1f))
                    TextButton(onClick = { Booster.killApp(ctx, a.pkg); msg = "${a.label} dihentikan." }) { Text("Hentikan") }
                    TextButton(onClick = {
                        try {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) { msg = "Tidak bisa membuka info aplikasi." }
                    }) { Text("Info") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- INFO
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
        Text("mizzxproject.id Performance Control v3.0")
        Text("Developer: mizzxproject.id")
        Text(
            "Catatan: Android membatasi aplikasi pihak ketiga. Aplikasi ini tidak bisa mengubah " +
                "kecepatan CPU/GPU atau mengukur FPS game lain tanpa akses root. Fitur yang tersedia " +
                "bekerja lewat pembersihan proses, Jangan Ganggu, kecerahan, dan monitor sistem.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
