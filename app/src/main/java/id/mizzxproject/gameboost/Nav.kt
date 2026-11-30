package id.mizzxproject.gameboost

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Indeks layar. Menu utama di bilah bawah, sisanya lewat tab Menu. */
object Dest {
    const val HOME = 0
    const val TELE = 1
    const val BOOST = 2
    const val DISPLAY = 3
    const val CONSOLE = 4
    const val GAME_PICKER = 5
    const val APPS = 6
    const val HISTORY = 7
    const val PLANS = 8
    const val SETTINGS = 9
    const val GAME_SPACE = 10
    const val MENU = 11

    /** Tombol bilah bawah yang menyala untuk layar [d]. */
    fun root(d: Int) = when (d) {
        HOME, TELE, BOOST -> d
        GAME_SPACE, GAME_PICKER -> GAME_SPACE
        else -> MENU
    }

    /** Tujuan saat tombol Kembali ditekan. */
    fun back(d: Int) = when (d) {
        GAME_PICKER -> GAME_SPACE
        DISPLAY, CONSOLE, APPS, HISTORY, PLANS, SETTINGS -> MENU
        else -> HOME
    }
}

private val bottomItems = listOf(
    "Beranda" to Dest.HOME,
    "Game Space" to Dest.GAME_SPACE,
    "Boost" to Dest.BOOST,
    "Telemetri" to Dest.TELE,
    "Menu" to Dest.MENU
)

@Composable
fun BottomBar(current: Int, onSelect: (Int) -> Unit) {
    val sel = Dest.root(current)
    Column(Modifier.background(Pal.bg).navigationBarsPadding()) {
        HorizontalDivider(color = Pal.line)
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            bottomItems.forEach { (label, dest) ->
                val on = sel == dest
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSelect(dest) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        label, fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) Pal.text else Pal.muted, maxLines = 1
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.height(3.dp).width(18.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (on) Pal.accent else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
fun MenuTab(tier: Tier, onGo: (Int) -> Unit) {
    val rows = listOf(
        Triple("Display", "Refresh rate dan mode layar", Dest.DISPLAY),
        Triple("Konsol", "Mode otomatis, overlay, crosshair", Dest.CONSOLE),
        Triple("Aplikasi", "Hentikan atau buka info aplikasi", Dest.APPS),
        Triple("Riwayat", "Durasi main dan statistik", Dest.HISTORY),
        Triple("Paket", "Paket kamu: ${tier.label}", Dest.PLANS),
        Triple("Pengaturan", "Tampilan, peringatan, izin", Dest.SETTINGS)
    )
    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Menu", style = MaterialTheme.typography.headlineMedium)
        rows.forEach { (title, desc, dest) ->
            Surface(
                shape = RoundedCornerShape(16.dp), color = Pal.surface,
                border = BorderStroke(1.dp, Pal.line),
                modifier = Modifier.fillMaxWidth().clickable { onGo(dest) }
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.Medium)
                        Hint(desc)
                    }
                    Text("›", color = Pal.muted, fontSize = 22.sp)
                }
            }
        }
    }
}
