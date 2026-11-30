package id.mizzxproject.gameboost

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- SKOR PERFORMA
@Composable
fun ScoreCard(score: Int, busy: Boolean, result: String, onBoost: () -> Unit) {
    val anim by animateFloatAsState(targetValue = score / 100f, animationSpec = tween(900), label = "score")
    val spinT = rememberInfiniteTransition(label = "spin")
    val spin by spinT.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "spinAngle"
    )
    val col = when {
        score >= 70 -> Pal.accent
        score >= 45 -> Color(0xFFFFC857)
        else -> Pal.danger
    }
    Panel {
        Box(Modifier.fillMaxWidth().height(196.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(176.dp)) {
                val stroke = 14.dp.toPx()
                val topLeft = Offset(stroke / 2, stroke / 2)
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = Pal.surfaceHi, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = topLeft, size = arc, style = Stroke(width = stroke)
                )
                if (busy) {
                    drawArc(
                        color = col, startAngle = spin, sweepAngle = 90f, useCenter = false,
                        topLeft = topLeft, size = arc, style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                } else {
                    drawArc(
                        color = col, startAngle = -90f, sweepAngle = 360f * anim, useCenter = false,
                        topLeft = topLeft, size = arc, style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${(anim * 100).toInt()}", fontSize = 46.sp, fontWeight = FontWeight.SemiBold)
                Text(if (busy) "Membersihkan..." else Perf.label(score), color = Pal.muted, fontSize = 13.sp)
            }
        }
        if (result.isNotEmpty()) {
            Text(
                result, color = Pal.accent, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(4.dp))
        PrimaryButton(if (busy) "Memproses..." else "Boost sekarang", Modifier.fillMaxWidth(), enabled = !busy, onClick = onBoost)
    }
}

// ---------------------------------------------------------------- RIWAYAT
private fun dayStart(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun fmtDur(sec: Int): String =
    if (sec >= 3600) "${sec / 3600} j ${(sec % 3600) / 60} m" else "${sec / 60} menit"

@Composable
fun HistoryTab(store: Store, apps: List<AppItem>) {
    var list by remember { mutableStateOf(store.sessions()) }
    val labels = remember(apps) { apps.associate { it.pkg to it.label } }
    val dayMs = 86_400_000L
    val today = remember(list) { dayStart(System.currentTimeMillis()) }
    val days = remember(list) { (6 downTo 0).map { today - it * dayMs } }
    val mins = remember(list) { days.map { d -> list.filter { dayStart(it.start) == d }.sumOf { it.durSec } / 60f } }
    val week = list.filter { it.start >= days.first() }
    val weekMin = week.sumOf { it.durSec } / 60
    val temps = week.filter { it.avgTemp > 0f }.map { it.avgTemp }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale("id", "ID")) }
    val rowFmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale("id", "ID")) }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Riwayat", style = MaterialTheme.typography.headlineMedium)
        Hint("Durasi main tiap hari selama 7 hari terakhir.")

        Panel {
            val maxM = maxOf(mins.maxOrNull() ?: 0f, 1f)
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val slot = size.width / 7f
                val barW = slot * 0.5f
                mins.forEachIndexed { i, m ->
                    val h = (size.height * (m / maxM)).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = if (i == 6) Pal.accent else Pal.accent.copy(alpha = 0.35f),
                        topLeft = Offset(slot * i + (slot - barW) / 2f, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                days.forEach { d ->
                    Text(
                        dayFmt.format(Date(d)), Modifier.weight(1f), textAlign = TextAlign.Center,
                        color = Pal.muted, fontSize = 11.sp
                    )
                }
            }
        }

        Panel {
            Text("MINGGU INI", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Text("Total main: ${fmtDur(weekMin * 60)}")
            Text("Jumlah sesi: ${week.size}")
            Text("Suhu rata-rata: " + if (temps.isEmpty()) "-" else "%.1f°C".format(temps.average()))
            Text("Baterai terpakai: ${week.sumOf { it.battUsed }}%")
        }

        SectionLabel("Sesi terakhir")
        if (list.isEmpty()) {
            Hint(
                "Belum ada sesi. Tandai game di tab Game, izinkan Usage Access, dan aktifkan " +
                    "Pemantauan di Pengaturan. Sesi di bawah 1 menit tidak dicatat."
            )
        }
        list.takeLast(15).reversed().forEach { s ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(labels[s.pkg] ?: s.pkg, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(fmtDur(s.durSec), color = Pal.accent, fontSize = 13.sp)
                }
                Hint(
                    rowFmt.format(Date(s.start)) +
                        (if (s.avgTemp > 0f) " · %.1f°C".format(s.avgTemp) else "") +
                        " · -${s.battUsed}%"
                )
            }
        }
        if (list.isNotEmpty()) {
            GhostButton("Hapus riwayat", Modifier.fillMaxWidth()) { store.clearSessions(); list = emptyList() }
        }
    }
}

// ---------------------------------------------------------------- FITUR PRO
@Composable
fun ProLock(feature: String) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(Pal.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Text("PRO", color = Pal.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
        Spacer(Modifier.height(18.dp))
        Text("$feature khusus Pro", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Lisensi kamu saat ini Basic. Upgrade ke Pro untuk membuka Mode Gaming Otomatis, " +
                "Performa Tetap, overlay FPS/telemetri, crosshair, dan profil per game.",
            color = Pal.muted, fontSize = 13.sp, textAlign = TextAlign.Center
        )
        if (Config.contactReady()) {
            Spacer(Modifier.height(20.dp))
            PrimaryButton("Upgrade ke Pro", Modifier.fillMaxWidth()) {
                Config.openContact(ctx, License.deviceId(ctx))
            }
        }
    }
}

// ---------------------------------------------------------------- PROFIL PER GAME
@Composable
fun ProfileDialog(app: AppItem, store: Store, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val rates = remember { DisplayCtl.supportedRates(ctx) }
    var hz by remember { mutableIntStateOf(store.gpInt(app.pkg, "hz", 0)) }
    var dnd by remember { mutableStateOf(store.gpBool(app.pkg, "dnd", true)) }
    var clean by remember { mutableStateOf(store.gpBool(app.pkg, "clean", true)) }
    var cross by remember { mutableStateOf(store.gpBool(app.pkg, "cross", false)) }
    val selIdx = if (hz == 0) 0 else (rates.indexOf(hz) + 1).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Pal.surface,
        title = { Text(app.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Hint("Berlaku otomatis saat game ini dibuka. Mode Gaming Otomatis dan tanda Auto harus aktif.")
                SectionLabel("Refresh rate")
                ChoiceRow(listOf("Default") + rates.map { "$it Hz" }, selIdx) { i ->
                    hz = if (i == 0) 0 else rates[i - 1]
                }
                ToggleRow("Jangan Ganggu", dnd) { dnd = it }
                ToggleRow("Bersihkan RAM", clean) { clean = it }
                ToggleRow("Tampilkan crosshair", cross) { cross = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                store.setGpInt(app.pkg, "hz", hz)
                store.setGpBool(app.pkg, "dnd", dnd)
                store.setGpBool(app.pkg, "clean", clean)
                store.setGpBool(app.pkg, "cross", cross)
                onClose()
            }) { Text("Simpan", color = Pal.accent) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Batal", color = Pal.muted) } }
    )
}

// ---------------------------------------------------------------- TAMPILAN
@Composable
fun AccentPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Pal.accents.forEachIndexed { i, (_, c) ->
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(c)
                    .border(if (selected == i) 2.dp else 0.dp, Pal.text, CircleShape)
                    .clickable { onSelect(i) }
            )
        }
    }
}

// ---------------------------------------------------------------- WIZARD IZIN
private data class PermItem(val title: String, val desc: String, val granted: Boolean, val action: () -> Unit)

private fun notifGranted(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(800); tick++ } }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    fun open(i: Intent) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
    }

    val items = remember(tick) {
        listOf(
            PermItem("Notifikasi", "Untuk peringatan suhu dan baterai.", notifGranted(ctx)) {
                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            PermItem("Usage Access", "Mendeteksi game yang dibuka dan mencatat riwayat.", Svc.hasUsageAccess(ctx)) {
                open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
            PermItem("Jangan Ganggu", "Menyenyapkan notifikasi saat boost atau main game.", Booster.hasDndAccess(ctx)) {
                open(Booster.dndSettingsIntent())
            },
            PermItem("Ubah pengaturan sistem", "Mengatur kecerahan dan refresh rate.", Booster.canWriteSettings(ctx)) {
                open(Booster.writeSettingsIntent(ctx))
            },
            PermItem("Tampil di atas aplikasi", "Overlay FPS, telemetri, dan crosshair.", Settings.canDrawOverlays(ctx)) {
                open(Booster.overlayIntent(ctx))
            }
        )
    }

    Column(
        Modifier.fillMaxSize().background(Pal.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Siapkan izin", style = MaterialTheme.typography.headlineMedium)
        Hint("Semua izin opsional. Aktifkan yang kamu butuhkan, sisanya bisa diatur nanti di Pengaturan.")
        Spacer(Modifier.height(4.dp))
        items.forEach { it ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(it.title, fontWeight = FontWeight.Medium)
                        Hint(it.desc)
                    }
                    if (it.granted) Text("Aktif", color = Pal.accent, fontSize = 13.sp)
                    else TextButton(onClick = it.action) { Text("Izinkan", color = Pal.accent) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Mulai", Modifier.fillMaxWidth(), onClick = onDone)
    }
}
