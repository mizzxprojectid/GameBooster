package id.mizzxproject.gameboost

import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun Mini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Text(label.uppercase(), color = Pal.muted, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Game Space: pusat game. Basic: kondisi HP + Boost & Mainkan (maks 2 game).
 * Pro: game tanpa batas, Auto, profil per game, refresh rate, overlay telemetri.
 * Experience/Lifetime: + overlay FPS dan crosshair.
 */
@Composable
fun GameSpaceTab(
    store: Store, apps: List<AppItem>, favs: Set<String>, autos: Set<String>, tier: Tier,
    onUpsell: (Feature) -> Unit, onAuto: (String) -> Unit, onManage: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf(Booster.stats(ctx)) }
    var busy by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var profileFor by remember { mutableStateOf<AppItem?>(null) }
    var ovStats by remember { mutableStateOf(store.ovStats) }
    var ovFps by remember { mutableStateOf(store.ovFps) }
    var cross by remember { mutableStateOf(store.crosshair) }
    var hzIdx by remember { mutableIntStateOf(0) }
    val rates = remember { DisplayCtl.supportedRates(ctx) }
    LaunchedEffect(Unit) { while (true) { st = Booster.stats(ctx); delay(2000) } }

    fun open(i: android.content.Intent) {
        try { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }

    fun overlayMissing(): Boolean {
        if (Settings.canDrawOverlays(ctx)) return false
        open(Booster.overlayIntent(ctx))
        status = "Izinkan 'Tampil di atas aplikasi lain', lalu aktifkan lagi."
        return true
    }

    fun play(app: AppItem) {
        scope.launch {
            busy = app.pkg
            val prof = tier.has(Feature.GAME_PROFILE)
            val clean = if (prof) store.gpBool(app.pkg, "clean", true) else store.cleanRam
            val dnd = if (prof) store.gpBool(app.pkg, "dnd", true) else store.dnd
            val hz = if (prof) store.gpInt(app.pkg, "hz", 0) else 0
            if (dnd && !Booster.hasDndAccess(ctx)) {
                open(Booster.dndSettingsIntent())
                status = "Beri izin Jangan Ganggu untuk app ini, lalu tekan Mainkan lagi."
                busy = null
                return@launch
            }
            val before = Booster.stats(ctx).ramUsedMb
            var n = 0
            if (clean) {
                n = withContext(Dispatchers.Default) { Booster.cleanBackground(ctx, app.pkg) }
                delay(800)
            }
            val freed = maxOf(0L, before - Booster.stats(ctx).ramUsedMb)
            if (dnd) Booster.setDnd(ctx, true)
            if (hz > 0) DisplayCtl.set(ctx, hz)
            store.addBoost(n, freed.toInt())
            status = "$n aplikasi dihentikan, RAM bebas $freed MB."
            Booster.launch(ctx, app.pkg)
            busy = null
        }
    }

    val favApps = apps.filter { it.pkg in favs }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Game Space", style = MaterialTheme.typography.headlineMedium)
        Hint("Pusat game kamu: bersihkan RAM, senyapkan notifikasi, lalu langsung main.")

        Panel {
            Row(Modifier.fillMaxWidth()) {
                Mini("Skor", Perf.score(st).toString(), Modifier.weight(1f))
                Mini("RAM", "${st.ramUsedMb * 100 / st.ramTotalMb.coerceAtLeast(1)}%", Modifier.weight(1f))
                Mini("Suhu", "${st.tempC}°", Modifier.weight(1f))
                Mini("Baterai", "${st.battPct}%", Modifier.weight(1f))
            }
            Text(
                Perf.label(Perf.score(st)) + if (st.tempC >= 40f) " · HP panas, istirahatkan sebentar" else "",
                color = if (st.tempC >= 40f) Pal.danger else Pal.muted,
                fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
        }

        SectionLabel("Game kamu")
        if (!tier.has(Feature.UNLIMITED_GAMES)) {
            Hint("Basic: ${favs.size}/${Plans.BASIC_MAX_GAMES} game. Pro untuk game tanpa batas.")
        }
        if (favApps.isEmpty()) Hint("Belum ada game. Ketuk 'Tambah / kelola game' di bawah.")
        favApps.forEach { app ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(if (tier.has(Feature.AUTO_MODE)) "Auto" else "Auto · Pro", fontSize = 12.sp, color = Pal.muted)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = app.pkg in autos, onCheckedChange = { onAuto(app.pkg) }, colors = accentSwitchColors())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        if (busy == app.pkg) "Memproses..." else "Mainkan", Modifier.weight(1f), enabled = busy == null
                    ) { play(app) }
                    GhostButton(
                        if (tier.has(Feature.GAME_PROFILE)) "Profil" else "Profil · Pro", Modifier.weight(1f)
                    ) { if (tier.has(Feature.GAME_PROFILE)) profileFor = app else onUpsell(Feature.GAME_PROFILE) }
                }
            }
        }
        GhostButton("Tambah / kelola game", Modifier.fillMaxWidth()) { onManage() }

        SectionLabel("Alat cepat")
        Panel {
            Text(if (tier.has(Feature.DISPLAY_HZ)) "Refresh rate" else "Refresh rate · Pro")
            ChoiceRow(listOf("Auto") + rates.map { "$it Hz" }, hzIdx) { i ->
                if (!tier.has(Feature.DISPLAY_HZ)) {
                    onUpsell(Feature.DISPLAY_HZ)
                } else if (!Booster.canWriteSettings(ctx)) {
                    open(Booster.writeSettingsIntent(ctx))
                    status = "Izinkan 'Ubah pengaturan sistem', lalu pilih lagi."
                } else {
                    hzIdx = i
                    if (i == 0) { DisplayCtl.reset(ctx); status = "Refresh rate dikembalikan ke otomatis." }
                    else status = if (DisplayCtl.set(ctx, rates[i - 1])) "Diminta ${rates[i - 1]} Hz." else "HP ini tidak mengizinkan perubahan."
                }
            }
            GatedToggle("Overlay telemetri", Feature.OVERLAY_STATS, tier, ovStats, onUpsell) { on ->
                if (on && overlayMissing()) return@GatedToggle
                ovStats = on; store.ovStats = on; Svc.syncOverlay(ctx, store)
            }
            GatedToggle("Overlay FPS", Feature.OVERLAY_FPS, tier, ovFps, onUpsell) { on ->
                if (on && overlayMissing()) return@GatedToggle
                ovFps = on; store.ovFps = on; Svc.syncOverlay(ctx, store)
            }
            GatedToggle("Crosshair", Feature.CROSSHAIR, tier, cross, onUpsell) { on ->
                if (on && overlayMissing()) return@GatedToggle
                cross = on; store.crosshair = on; Svc.syncOverlay(ctx, store)
            }
        }

        if (status.isNotEmpty()) Text(status, color = Pal.accent, fontSize = 13.sp)
    }
    profileFor?.let { ProfileDialog(it, store) { profileFor = null } }
}
