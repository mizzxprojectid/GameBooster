package id.mizzxproject.gameboost

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
        val st0 = Store(this)
        applyTheme(st0)
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize(), color = Pal.bg) {
                    var lic by remember { mutableStateOf(License.current(this@MainActivity)) }
                    fun refresh() {
                        lic = License.current(this@MainActivity)
                        applyTheme(st0)
                        Svc.syncWatcher(this@MainActivity, st0)
                        Svc.syncOverlay(this@MainActivity, st0)
                    }
                    if (trace != null) {
                        CrashScreen(trace) { crash.edit().clear().apply(); recreate() }
                    } else {
                        // Basic gratis: app langsung terbuka tanpa key.
                        App(
                            lic = lic,
                            onLicenseChanged = { refresh() },
                            onLogout = { License.logout(this@MainActivity); refresh() }
                        )
                    }
                }
            }
        }
    }
}

/** Tema kustom hanya untuk paket yang membukanya; selain itu pakai tema bawaan. */
private fun ComponentActivity.applyTheme(st: Store) {
    if (License.tier(this).has(Feature.THEMES)) Pal.apply(st.accentIdx, st.amoled) else Pal.apply(0, false)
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
fun App(lic: License.Result?, onLicenseChanged: () -> Unit, onLogout: () -> Unit) {
    val okLic = lic as? License.Result.Ok
    val tier = okLic?.tier ?: Tier.BASIC
    var upsell by remember { mutableStateOf<Feature?>(null) }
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
    var wizard by remember { mutableStateOf(!store.onboarded) }
    LaunchedEffect(Unit) { Svc.syncWatcher(ctx, store) }
    val titles = listOf("Beranda", "Telemetri", "Boost", "Display", "Konsol", "Game", "Aplikasi", "Riwayat", "Paket", "Pengaturan")
    val plansTab = 8

    if (wizard) {
        OnboardingScreen { store.onboarded = true; wizard = false }
        return
    }

    Scaffold(containerColor = Pal.bg, topBar = {
        Column(Modifier.background(Pal.bg).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(Pal.accent))
                Spacer(Modifier.width(10.dp))
                Text("Performance Control", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    tier.label.uppercase(), color = Pal.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { tab = plansTab }
                )
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                titles.forEachIndexed { i, t ->
                    val on = tab == i
                    Column(
                        Modifier.clip(RoundedCornerShape(10.dp)).clickable { tab = i }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            t, fontSize = 14.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (on) Pal.text else Pal.muted
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.height(2.dp).width(18.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (on) Pal.accent else Pal.bg)
                        )
                    }
                }
            }
            HorizontalDivider(color = Pal.line)
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> DashTab(store)
                1 -> TeleTab(tele)
                2 -> BoostTab(store, apps, favs, selected) { selected = it }
                3 -> DisplayTab(tier) { upsell = it }
                4 -> ConsoleTab(store, tier) { upsell = it }
                5 -> GameTab(store, apps, favs, autos, tier, onUpsell = { upsell = it }, onToggle = { pkg ->
                    if (pkg !in favs && !tier.has(Feature.UNLIMITED_GAMES) && favs.size >= Plans.BASIC_MAX_GAMES) {
                        upsell = Feature.UNLIMITED_GAMES
                    } else {
                        store.toggleGame(pkg)
                        favs = store.games
                        autos = store.autoGames
                        if (pkg !in favs && selected == pkg) selected = null
                    }
                }, onAuto = { pkg ->
                    if (pkg !in autos && !tier.has(Feature.AUTO_MODE)) upsell = Feature.AUTO_MODE
                    else {
                        store.toggleAuto(pkg)
                        autos = store.autoGames
                    }
                })
                6 -> AppsTab(apps)
                7 -> HistoryTab(store, apps, tier) { upsell = it }
                8 -> PlansTab(tier, okLic, (lic as? License.Result.Fail)?.reason, onLicenseChanged)
                else -> InfoTab(store, okLic, tier, { wizard = true }, { tab = plansTab }, { upsell = it }, onLogout)
            }
        }
    }
    upsell?.let { f ->
        UpsellDialog(f, onPlans = { upsell = null; tab = plansTab }, onDismiss = { upsell = null })
    }
}

@Composable
fun Header() {
    Column {
        Text("Ringkasan", style = MaterialTheme.typography.headlineMedium)
        Text("Kondisi perangkat saat ini", color = Pal.muted, fontSize = 13.sp)
    }
}

@Composable
fun StatCard(title: String, value: String, ratio: Float) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = Pal.muted, modifier = Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
            color = Pal.accent, trackColor = Pal.surfaceHi, gapSize = 0.dp, drawStopIndicator = {}
        )
    }
}

@Composable
fun InfoCard(title: String, lines: List<String>, warn: String? = null) {
    Panel {
        Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = Pal.muted)
        Spacer(Modifier.height(2.dp))
        lines.forEach { Text(it) }
        if (warn != null) Text(warn, color = Pal.danger, fontSize = 13.sp)
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Pal.accent, checkedThumbColor = Pal.onAccent,
                uncheckedTrackColor = Pal.surfaceHi, uncheckedThumbColor = Pal.muted,
                uncheckedBorderColor = Pal.line
            )
        )
    }
}

// ---------------------------------------------------------------- BERANDA
@Composable
fun DashTab(store: Store) {
    val ctx = LocalContext.current
    var st by remember { mutableStateOf(Booster.stats(ctx)) }
    var freqs by remember { mutableStateOf(Booster.cpuFreqsMhz()) }
    var boosting by remember { mutableStateOf(false) }
    var boostMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (true) { st = Booster.stats(ctx); freqs = Booster.cpuFreqsMhz(); delay(2000) }
    }
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Header()
        ScoreCard(Perf.score(st), boosting, boostMsg) {
            scope.launch {
                boosting = true
                val r = withContext(Dispatchers.Default) { Perf.quickBoost(ctx, store) }
                boostMsg = "${r.first} aplikasi dihentikan · RAM bebas ${r.second} MB"
                st = Booster.stats(ctx)
                boosting = false
            }
        }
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
        SectionLabel("Profil performa")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Gaming", Modifier.weight(1f), enabled = !busy) { profile("gaming") }
            GhostButton("Seimbang", Modifier.weight(1f), enabled = !busy) { profile("balanced") }
            GhostButton("Hemat", Modifier.weight(1f), enabled = !busy) { profile("saver") }
        }

        HorizontalDivider()
        SectionLabel("Boost game")
        ToggleRow("Bersihkan RAM", cleanRam) { cleanRam = it; store.cleanRam = it }
        ToggleRow("Mode Jangan Ganggu", dnd) { dnd = it; store.dnd = it }

        if (favApps.isEmpty()) Hint("Belum ada game. Tambahkan di tab Game.")
        favApps.forEach { app ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(app.pkg) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected == app.pkg, onClick = { onSelect(app.pkg) },
                    colors = RadioButtonDefaults.colors(selectedColor = Pal.accent, unselectedColor = Pal.muted)
                )
                Text(app.label)
            }
        }
        PrimaryButton(if (busy) "Memproses..." else "Boost & Mainkan", Modifier.fillMaxWidth(), enabled = selected != null && !busy) { runBoost(true) }
        GhostButton("Boost saja", Modifier.fillMaxWidth(), enabled = !busy) { runBoost(false) }
        GhostButton("Matikan Jangan Ganggu", Modifier.fillMaxWidth()) { Booster.setDnd(ctx, false); status = "Jangan Ganggu dimatikan." }

        HorizontalDivider()
        SectionLabel("Alat")
        Text("Kecerahan layar: ${bright.toInt()}%")
        Slider(
            colors = SliderDefaults.colors(thumbColor = Pal.accent, activeTrackColor = Pal.accent, inactiveTrackColor = Pal.surfaceHi),
            value = bright, onValueChange = { bright = it }, valueRange = 5f..100f,
            onValueChangeFinished = {
                if (Booster.canWriteSettings(ctx)) Booster.setBrightness(ctx, bright.toInt())
                else {
                    safe { ctx.startActivity(Booster.writeSettingsIntent(ctx)) }
                    status = "Izinkan 'Ubah pengaturan sistem', lalu geser lagi."
                }
            }
        )
        GhostButton("Kecerahan otomatis", Modifier.fillMaxWidth()) {
            if (Booster.canWriteSettings(ctx)) { Booster.setAutoBrightness(ctx); status = "Kecerahan otomatis aktif." }
            else safe { ctx.startActivity(Booster.writeSettingsIntent(ctx)) }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("Hemat baterai", Modifier.weight(1f)) { safe { ctx.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            GhostButton("Penyimpanan", Modifier.weight(1f)) { safe { ctx.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }

        if (status.isNotEmpty()) Text(status, color = Pal.accent, fontSize = 13.sp)
    }
}

// ---------------------------------------------------------------- GAME
@Composable
fun GameTab(
    store: Store, apps: List<AppItem>, favs: Set<String>, autos: Set<String>, tier: Tier,
    onUpsell: (Feature) -> Unit, onToggle: (String) -> Unit, onAuto: (String) -> Unit
) {
    var q by remember { mutableStateOf("") }
    var profileFor by remember { mutableStateOf<AppItem?>(null) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Game", style = MaterialTheme.typography.headlineMedium)
        if (!tier.has(Feature.UNLIMITED_GAMES)) {
            Hint("Basic: ${favs.size}/${Plans.BASIC_MAX_GAMES} game favorit. Upgrade ke Pro untuk tanpa batas.")
        }
        Hint("Centang untuk favorit (dicatat di Riwayat). Aktifkan 'Auto' agar mode gaming otomatis jalan saat game dibuka. Ketuk 'Profil' untuk pengaturan per game.")
        SearchField(q) { q = it }
        LazyColumn {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = a.pkg in favs, onCheckedChange = { onToggle(a.pkg) },
                        colors = CheckboxDefaults.colors(checkedColor = Pal.accent, checkmarkColor = Pal.onAccent, uncheckedColor = Pal.muted)
                    )
                    Text(a.label, Modifier.weight(1f))
                    if (a.pkg in favs) {
                        TextButton(onClick = { if (tier.has(Feature.GAME_PROFILE)) profileFor = a else onUpsell(Feature.GAME_PROFILE) }) {
                            Text("Profil", color = Pal.accent, fontSize = 12.sp)
                        }
                        Text("Auto", fontSize = 12.sp, color = Pal.muted)
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = a.pkg in autos, onCheckedChange = { onAuto(a.pkg) }, colors = accentSwitchColors())
                    }
                }
            }
        }
    }
    profileFor?.let { ProfileDialog(it, store) { profileFor = null } }
}

// ---------------------------------------------------------------- APLIKASI
@Composable
fun AppsTab(apps: List<AppItem>) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Aplikasi", style = MaterialTheme.typography.headlineMedium)
        SearchField(q) { q = it }
        if (msg.isNotEmpty()) Hint(msg)
        LazyColumn {
            items(apps.filter { it.label.contains(q, ignoreCase = true) }, key = { it.pkg }) { a ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.label, Modifier.weight(1f))
                    TextButton(onClick = { Booster.killApp(ctx, a.pkg); msg = "${a.label} dihentikan." }) { Text("Hentikan", color = Pal.danger) }
                    TextButton(onClick = {
                        try {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) { msg = "Tidak bisa membuka info aplikasi." }
                    }) { Text("Info", color = Pal.accent) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- INFO
@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { Text("Cari aplikasi", color = Pal.muted) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Pal.accent, unfocusedBorderColor = Pal.line, cursorColor = Pal.accent,
            focusedContainerColor = Pal.surface, unfocusedContainerColor = Pal.surface
        )
    )
}

@Composable
fun InfoTab(
    store: Store, lic: License.Result.Ok?, tier: Tier, onOpenWizard: () -> Unit,
    onPlans: () -> Unit, onUpsell: (Feature) -> Unit, onLogout: () -> Unit
) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var accent by remember { mutableIntStateOf(store.accentIdx) }
    var amoled by remember { mutableStateOf(store.amoled) }
    var alerts by remember { mutableStateOf(store.alertsOn) }
    val temps = listOf(40, 42, 45)
    var tempIdx by remember { mutableIntStateOf(temps.indexOf(store.alertTemp).coerceAtLeast(0)) }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineMedium)

        Panel {
            Text("LISENSI", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Pal.accent))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (lic == null) "Basic · Gratis" else "${tier.label} · ${License.expiryText(lic.expiryDay)}",
                    fontWeight = FontWeight.Medium
                )
            }
            Hint("ID perangkat: ${License.deviceId(ctx)}")
            if (tier != Tier.LIFETIME) GhostButton("Lihat paket & upgrade", Modifier.fillMaxWidth()) { onPlans() }
        }

        Panel {
            Text("TAMPILAN", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Spacer(Modifier.height(4.dp))
            AccentPicker(accent) {
                if (it != 0 && !tier.has(Feature.THEMES)) onUpsell(Feature.THEMES)
                else { accent = it; store.accentIdx = it; Pal.apply(it, amoled && tier.has(Feature.THEMES)) }
            }
            Spacer(Modifier.height(6.dp))
            GatedToggle("Mode AMOLED (hitam pekat)", Feature.THEMES, tier, amoled, onUpsell) {
                amoled = it; store.amoled = it; Pal.apply(accent, it)
            }
        }

        Panel {
            Text("PEMANTAUAN", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            ToggleRow("Pantau game & peringatan", alerts) {
                alerts = it; store.alertsOn = it; Svc.syncWatcher(ctx, store)
            }
            Hint("Mencatat riwayat game favorit dan mengirim notifikasi saat HP panas, baterai penuh, atau baterai rendah.")
            Text("Peringatan suhu mulai dari")
            ChoiceRow(temps.map { "$it°C" }, tempIdx) { tempIdx = it; store.alertTemp = temps[it] }
            Spacer(Modifier.height(4.dp))
            GhostButton("Atur izin", Modifier.fillMaxWidth()) { onOpenWizard() }
        }

        Panel {
            Text("STATISTIK", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Text("Total boost: ${store.boostCount}")
            Text("Aplikasi dihentikan: ${store.totalKilled}")
            Text("RAM dibebaskan (boost terakhir): ${store.lastFreed} MB")
        }
        Panel {
            Text("TENTANG", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Text("mizzxproject.id Performance Control Edition v3.3")
            Text("Developer: mizzxproject.id")
            Hint(
                "Tips: tambahkan tombol Boost di panel Quick Settings (edit panel, cari 'Boost') " +
                    "atau widget 'Boost 1 ketuk' di layar utama.\n\n" +
                    "Catatan: Android membatasi aplikasi pihak ketiga. Aplikasi ini tidak bisa mengubah " +
                    "kecepatan CPU/GPU atau mengukur FPS game lain tanpa akses root. Fitur yang tersedia " +
                    "bekerja lewat pembersihan proses, Jangan Ganggu, kecerahan, dan monitor sistem."
            )
        }
        if (lic != null) GhostButton("Hapus lisensi dari HP ini", Modifier.fillMaxWidth()) { confirm = true }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = Pal.surface,
        title = { Text("Hapus lisensi?") },
        text = { Text("Key akan dihapus dari HP ini dan app kembali ke paket Basic. Masukkan key lagi untuk mengaktifkan paket berbayar.") },
        confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("Hapus", color = Pal.danger) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal", color = Pal.muted) } }
    )
}
