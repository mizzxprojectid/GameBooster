package id.mizzxproject.gameboost

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoginScreen(onSuccess: () -> Unit) {
    val ctx = LocalContext.current
    val deviceId = remember { License.deviceId(ctx) }
    var key by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    fun clipboard() = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    fun submit() {
        if (key.isBlank()) { error = "Masukkan key lisensi."; return }
        when (val r = License.activate(ctx, key)) {
            is License.Result.Ok -> onSuccess()
            is License.Result.Fail -> error = r.reason
        }
    }

    Column(
        Modifier.fillMaxSize().background(Pal.bg).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(88.dp))

        // Logo sederhana: lingkaran aksen
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(Pal.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Box(Modifier.size(14.dp).clip(CircleShape).background(Pal.accent)) }

        Spacer(Modifier.height(24.dp))
        Text("Performance Control", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
        Spacer(Modifier.height(6.dp))
        Text("mizzxproject.id", color = Pal.muted, fontSize = 13.sp)

        Spacer(Modifier.height(48.dp))

        Column(Modifier.fillMaxWidth()) {
            Text("ID PERANGKAT", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(14.dp), color = Pal.surface,
                border = BorderStroke(1.dp, Pal.line),
                modifier = Modifier.fillMaxWidth().clickable {
                    clipboard().setPrimaryClip(ClipData.newPlainText("device", deviceId)); copied = true
                }
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        deviceId, Modifier.weight(1f), fontFamily = FontFamily.Monospace,
                        fontSize = 16.sp, letterSpacing = 1.sp, color = Pal.text
                    )
                    Text(if (copied) "Tersalin" else "Salin", color = Pal.accent, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Hint("Kirim ID ini ke pemilik (mizzxproject.id) untuk mendapat key. Key hanya berlaku di HP ini.")

            Spacer(Modifier.height(28.dp))

            Text("KEY LISENSI", style = MaterialTheme.typography.labelLarge, color = Pal.muted)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = key, onValueChange = { key = it; error = null },
                placeholder = { Text("Tempel key di sini", color = Pal.muted) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                textStyle = LocalTextStyleMono(),
                isError = error != null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Pal.accent, unfocusedBorderColor = Pal.line,
                    errorBorderColor = Pal.danger, cursorColor = Pal.accent,
                    focusedContainerColor = Pal.surface, unfocusedContainerColor = Pal.surface,
                    errorContainerColor = Pal.surface
                )
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(error ?: "", color = Pal.danger, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    val t = clipboard().primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                    if (t.isNotBlank()) { key = t; error = null }
                }) { Text("Tempel", color = Pal.accent, fontSize = 12.sp) }
            }

            Spacer(Modifier.height(12.dp))
            PrimaryButton("Masuk", Modifier.fillMaxWidth(), enabled = key.isNotBlank()) { submit() }
        }

        Spacer(Modifier.height(32.dp))
        if (Config.contactReady()) {
            GhostButton("Beli / minta key", Modifier.fillMaxWidth()) { Config.openContact(ctx, deviceId) }
            Spacer(Modifier.height(16.dp))
        }
        Text(
            "Belum punya key? Hubungi mizzxproject.id",
            color = Pal.muted, fontSize = 12.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun LocalTextStyleMono() = LocalTextStyle.current.copy(
    fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Pal.text
)
