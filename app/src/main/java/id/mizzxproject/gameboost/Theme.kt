package id.mizzxproject.gameboost

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Palet minimalis: satu warna aksen, garis tipis. Bisa diganti pengguna (aksen + AMOLED). */
object Pal {
    var bg by mutableStateOf(Color(0xFF0A0A0C))
    var surface by mutableStateOf(Color(0xFF131316))
    var surfaceHi by mutableStateOf(Color(0xFF1B1B20))
    var line by mutableStateOf(Color(0xFF26262C))
    var accent by mutableStateOf(Color(0xFF5EEAD4))
    val text = Color(0xFFF2F2F4)
    val muted = Color(0xFF8B8B95)
    val onAccent = Color(0xFF04201B)
    val danger = Color(0xFFFF6B6B)

    val accents = listOf(
        "Teal" to Color(0xFF5EEAD4), "Biru" to Color(0xFF7CB6FF), "Ungu" to Color(0xFFB69CFF),
        "Hijau" to Color(0xFF86EFAC), "Oranye" to Color(0xFFFFB86B), "Pink" to Color(0xFFFF9EC4)
    )

    fun apply(accentIdx: Int, amoled: Boolean) {
        accent = accents[accentIdx.coerceIn(0, accents.size - 1)].second
        if (amoled) {
            bg = Color(0xFF000000); surface = Color(0xFF0B0B0D)
            surfaceHi = Color(0xFF151518); line = Color(0xFF1F1F24)
        } else {
            bg = Color(0xFF0A0A0C); surface = Color(0xFF131316)
            surfaceHi = Color(0xFF1B1B20); line = Color(0xFF26262C)
        }
    }
}

/** Status lisensi untuk gating fitur Pro di UI. */
object Access { @Volatile var pro = false }

private val type = Typography(
    headlineMedium = Typography().headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 26.sp),
    titleLarge = Typography().titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = Typography().titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
    labelLarge = Typography().labelLarge.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.8.sp),
    bodyLarge = Typography().bodyLarge.copy(fontSize = 14.sp),
    bodyMedium = Typography().bodyMedium.copy(fontSize = 14.sp)
)

private val shapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Pal.accent, onPrimary = Pal.onAccent,
        secondary = Pal.accent, onSecondary = Pal.onAccent,
        background = Pal.bg, onBackground = Pal.text,
        surface = Pal.surface, onSurface = Pal.text,
        surfaceVariant = Pal.surfaceHi, onSurfaceVariant = Pal.muted,
        surfaceContainer = Pal.surface, surfaceContainerHigh = Pal.surfaceHi,
        outline = Pal.line, outlineVariant = Pal.line,
        error = Pal.danger
    )
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
}

@Composable
fun accentSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = Pal.accent, checkedThumbColor = Pal.onAccent,
    uncheckedTrackColor = Pal.surfaceHi, uncheckedThumbColor = Pal.muted,
    uncheckedBorderColor = Pal.line
)

/** Kartu datar dengan garis tipis. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Pal.surface,
        border = BorderStroke(1.dp, Pal.line)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

/** Judul bagian kecil berwarna redup. */
@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(), color = Pal.muted,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
fun Hint(text: String) {
    Text(text, color = Pal.muted, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Pal.accent, contentColor = Pal.onAccent,
            disabledContainerColor = Pal.surfaceHi, disabledContentColor = Pal.muted
        )
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Pal.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Pal.text)
    ) { Text(text, textAlign = TextAlign.Center) }
}
