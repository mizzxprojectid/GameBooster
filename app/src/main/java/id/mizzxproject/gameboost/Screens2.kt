package id.mizzxproject.gameboost

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- TELEMETRI
class TeleHistory {
    val ram = mutableStateListOf<Float>()
    val temp = mutableStateListOf<Float>()
    val cur = mutableStateListOf<Float>()
    val batt = mutableStateListOf<Float>()
    val cpu = mutableStateListOf<Float>()
    val hz = mutableStateListOf<Float>()

    private fun add(l: SnapshotStateList<Float>, v: Float) {
        l.add(v)
        if (l.size > 90) l.removeAt(0)
    }

    fun push(ctx: Context) {
        val s = Booster.stats(ctx)
        add(ram, s.ramUsedMb * 100f / s.ramTotalMb)
        add(temp, s.tempC)
        add(cur, s.currentMa.toFloat())
        add(batt, s.battPct.toFloat())
        add(cpu, (Booster.cpuFreqsMhz().maxOrNull() ?: 0).coerceAtLeast(0).toFloat())
        add(hz, DisplayCtl.current(ctx).toFloat())
    }
}

@Composable
fun Spark(title: String, data: List<Float>, unit: String, color: Color) {
    val cur = data.lastOrNull()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = Pal.muted, modifier = Modifier.weight(1f))
            Text((cur?.let { "%.1f".format(it) } ?: "-") + " $unit", fontWeight = FontWeight.Medium)
        }
        if (data.size > 1) {
            Hint("min %.1f · rata-rata %.1f · maks %.1f".format(data.min(), data.average(), data.max()))
        }
        run {
            Canvas(Modifier.fillMaxWidth().height(60.dp)) {
                if (data.size > 1) {
                    val lo = data.min()
                    val hi = data.max()
                    val rng = (hi - lo).coerceAtLeast(0.001f)
                    val path = Path()
                    data.forEachIndexed { i, v ->
                        val x = size.width * i / (data.size - 1)
                        val y = size.height * (1f - (v - lo) / rng)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color, style = Stroke(width = 4f))
                }
            }
        }
    }
}

@Composable
fun TeleTab(t: TeleHistory) {
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Telemetri", style = MaterialTheme.typography.headlineMedium)
        Hint("Grafik 90 detik terakhir, diperbarui tiap 1 detik.")
        Spark("RAM terpakai", t.ram, "%", Color(0xFF4FC3F7))
        Spark("Suhu baterai", t.temp, "°C", Color(0xFFFF7043))
        Spark("Arus baterai", t.cur, "mA", Color(0xFFFFEE58))
        Spark("Level baterai", t.batt, "%", Color(0xFF66BB6A))
        Spark("CPU (core tertinggi)", t.cpu, "MHz", Color(0xFFBA68C8))
        Spark("Refresh rate layar", t.hz, "Hz", Color(0xFF26C6DA))
    }
}

// ---------------------------------------------------------------- DISPLAY
@Composable
fun DisplayTab(tier: Tier, onUpsell: (Feature) -> Unit) {
    val ctx = LocalContext.current
    var cur by remember { mutableIntStateOf(DisplayCtl.current(ctx)) }
    var status by remember { mutableStateOf("") }
    val rates = remember { DisplayCtl.supportedRates(ctx) }
    val modes = remember { DisplayCtl.modes(ctx) }
    LaunchedEffect(Unit) { while (true) { cur = DisplayCtl.current(ctx); delay(1000) } }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Display", style = MaterialTheme.typography.headlineMedium)
        Text("Saat ini: $cur Hz", color = Pal.accent, fontWeight = FontWeight.Medium)
        if (!tier.has(Feature.DISPLAY_HZ)) Hint("Mengubah refresh rate dari app: paket Pro. Basic bisa melihat info layar dan membuka pengaturan sistem.")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rates.forEach { hz ->
                PrimaryButton("$hz Hz", Modifier.widthIn(min = 84.dp)) {
                    if (!tier.has(Feature.DISPLAY_HZ)) {
                        onUpsell(Feature.DISPLAY_HZ)
                    } else if (!Booster.canWriteSettings(ctx)) {
                        try { ctx.startActivity(Booster.writeSettingsIntent(ctx)) } catch (e: Exception) {}
                        status = "Izinkan 'Ubah pengaturan sistem', lalu pilih lagi."
                    } else {
                        status = if (DisplayCtl.set(ctx, hz)) "Diminta $hz Hz. Perubahan bisa butuh beberapa detik."
                        else "Gagal. HP ini tidak mengizinkan perubahan lewat cara ini."
                    }
                }
            }
            GhostButton("Auto", Modifier.widthIn(min = 84.dp)) { DisplayCtl.reset(ctx); status = "Dikembalikan ke otomatis." }
        }
        if (status.isNotEmpty()) Text(status, color = Pal.accent, fontSize = 13.sp)
        InfoCard("Mode layar yang didukung", modes)
        GhostButton("Buka pengaturan layar sistem", Modifier.fillMaxWidth()) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {}
        }
        Text(
            "Catatan: pada sebagian HP (Samsung, Xiaomi, Oppo, dll.) sistem bisa mengabaikan perubahan ini. " +
                "Kalau begitu, gunakan tombol pengaturan layar sistem di atas.",
            style = MaterialTheme.typography.bodySmall, color = Pal.muted
        )
    }
}

// ---------------------------------------------------------------- KONSOL
@Composable
fun ChoiceRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o ->
            FilterChip(
                selected = selected == i, onClick = { onSelect(i) }, label = { Text(o) },
                shape = RoundedCornerShape(10.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Pal.accent, selectedLabelColor = Pal.onAccent,
                    containerColor = Pal.surface, labelColor = Pal.muted
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = selected == i,
                    borderColor = Pal.line, selectedBorderColor = Pal.accent
                )
            )
        }
    }
}

@Composable
fun ConsoleTab(store: Store, tier: Tier, onUpsell: (Feature) -> Unit) {
    val ctx = LocalContext.current
    var auto by remember { mutableStateOf(store.autoMode) }
    var fixed by remember { mutableStateOf(store.fixedMode) }
    var autoRef by remember { mutableStateOf(store.autoRefresh) }
    var ovStats by remember { mutableStateOf(store.ovStats) }
    var ovFps by remember { mutableStateOf(store.ovFps) }
    var cross by remember { mutableStateOf(store.crosshair) }
    var style by remember { mutableIntStateOf(store.crossStyle) }
    var size by remember { mutableIntStateOf(store.crossSize) }
    var color by remember { mutableIntStateOf(store.crossColor) }
    var status by remember { mutableStateOf("") }

    fun open(i: Intent) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {} }

    fun overlayMissing(): Boolean {
        if (Settings.canDrawOverlays(ctx)) return false
        open(Booster.overlayIntent(ctx))
        status = "Izinkan 'Tampil di atas aplikasi lain', lalu aktifkan lagi."
        return true
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Konsol", style = MaterialTheme.typography.headlineMedium)

        SectionLabel("Mode otomatis")
        GatedToggle("Mode Gaming Otomatis", Feature.AUTO_MODE, tier, auto, onUpsell) { on ->
            if (on && !Svc.hasUsageAccess(ctx)) {
                open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                status = "Izinkan Usage Access untuk app ini, lalu aktifkan lagi."
            } else {
                auto = on; store.autoMode = on; Svc.syncWatcher(ctx, store)
            }
        }
        Text(
            "Saat game bertanda Auto (Game Space) dibuka: RAM dibersihkan, Jangan Ganggu aktif, " +
                "dan refresh rate dikunci tertinggi. Selesai otomatis saat keluar dari game.",
            style = MaterialTheme.typography.bodySmall, color = Pal.muted
        )
        GatedToggle("Kunci Hz tertinggi saat gaming", Feature.AUTO_MODE, tier, autoRef, onUpsell) { autoRef = it; store.autoRefresh = it }
        GatedToggle("Mode Performa Tetap", Feature.FIXED_MODE, tier, fixed, onUpsell) { on ->
            fixed = on; store.fixedMode = on; Svc.syncWatcher(ctx, store)
        }
        Text(
            "Menjaga HP tetap aktif (wake lock), mengunci refresh rate tertinggi, dan membersihkan " +
                "proses latar belakang tiap 60 detik. Menguras baterai lebih cepat.",
            style = MaterialTheme.typography.bodySmall, color = Pal.muted
        )

        HorizontalDivider()
        SectionLabel("Overlay")
        GatedToggle("Overlay FPS (frame layar)", Feature.OVERLAY_FPS, tier, ovFps, onUpsell) { on ->
            if (on && overlayMissing()) return@GatedToggle
            ovFps = on; store.ovFps = on; Svc.syncOverlay(ctx, store)
        }
        GatedToggle("Overlay telemetri (RAM/suhu/CPU)", Feature.OVERLAY_STATS, tier, ovStats, onUpsell) { on ->
            if (on && overlayMissing()) return@GatedToggle
            ovStats = on; store.ovStats = on; Svc.syncOverlay(ctx, store)
        }
        Text(
            "FPS yang tampil adalah laju frame layar, bukan FPS render internal game.",
            style = MaterialTheme.typography.bodySmall, color = Pal.muted
        )

        HorizontalDivider()
        SectionLabel("Crosshair")
        GatedToggle("Tampilkan crosshair", Feature.CROSSHAIR, tier, cross, onUpsell) { on ->
            if (on && overlayMissing()) return@GatedToggle
            cross = on; store.crosshair = on; Svc.syncOverlay(ctx, store)
        }
        if (tier.has(Feature.CROSSHAIR)) {
            Text("Gaya")
            ChoiceRow(Crosshair.styles, style) { style = it; store.crossStyle = it; if (cross) Svc.syncOverlay(ctx, store) }
            Text("Warna")
            ChoiceRow(Crosshair.colorNames, color) { color = it; store.crossColor = it; if (cross) Svc.syncOverlay(ctx, store) }
            Text("Ukuran: $size dp")
            Slider(
                colors = SliderDefaults.colors(thumbColor = Pal.accent, activeTrackColor = Pal.accent, inactiveTrackColor = Pal.surfaceHi),
                value = size.toFloat(), onValueChange = { size = it.toInt() }, valueRange = 10f..100f,
                onValueChangeFinished = { store.crossSize = size; if (cross) Svc.syncOverlay(ctx, store) }
            )
        }

        if (status.isNotEmpty()) Text(status, color = Pal.accent, fontSize = 13.sp)
    }
}
