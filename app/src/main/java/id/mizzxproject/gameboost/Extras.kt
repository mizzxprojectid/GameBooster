package id.mizzxproject.gameboost

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.display.DisplayManager
import android.os.Process
import android.provider.Settings
import android.view.Display
import android.view.View

/** Pengatur refresh rate layar (non-root, lewat Settings.System; hasil tergantung merek HP). */
object DisplayCtl {
    private fun display(ctx: Context): Display =
        (ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)

    fun supportedRates(ctx: Context): List<Int> =
        display(ctx).supportedModes.map { Math.round(it.refreshRate) }.distinct().sorted()

    fun current(ctx: Context): Int = Math.round(display(ctx).refreshRate)

    fun modes(ctx: Context): List<String> = display(ctx).supportedModes.map {
        "${it.physicalWidth}x${it.physicalHeight} @ ${Math.round(it.refreshRate)} Hz"
    }

    fun set(ctx: Context, hz: Int): Boolean {
        if (!Booster.canWriteSettings(ctx)) return false
        return try {
            val r = ctx.contentResolver
            Settings.System.putFloat(r, "min_refresh_rate", hz.toFloat())
            Settings.System.putFloat(r, "peak_refresh_rate", hz.toFloat())
            true
        } catch (e: Exception) { false }
    }

    fun lockMax(ctx: Context) {
        supportedRates(ctx).maxOrNull()?.let { set(ctx, it) }
    }

    fun reset(ctx: Context) {
        if (!Booster.canWriteSettings(ctx)) return
        try {
            val r = ctx.contentResolver
            Settings.System.putFloat(r, "min_refresh_rate", 0f)
            Settings.System.putFloat(r, "peak_refresh_rate", (supportedRates(ctx).maxOrNull() ?: 60).toFloat())
        } catch (e: Exception) { }
    }
}

/** Pengendali layanan latar belakang + izin. */
object Svc {
    fun syncOverlay(ctx: Context, s: Store) {
        val i = Intent(ctx, OverlayService::class.java)
        try {
            val t = License.tier(ctx)
            val any = (s.ovStats && t.has(Feature.OVERLAY_STATS)) ||
                (s.ovFps && t.has(Feature.OVERLAY_FPS)) ||
                (s.crosshair && t.has(Feature.CROSSHAIR))
            if (any) ctx.startForegroundService(i)
            else ctx.stopService(i)
        } catch (e: Exception) { }
    }

    /** Pemantau jalan jika peringatan/riwayat aktif (Basic) atau mode otomatis/tetap aktif (sesuai paket). */
    fun watcherNeeded(ctx: Context, s: Store): Boolean {
        val t = License.tier(ctx)
        return s.alertsOn ||
            (s.autoMode && t.has(Feature.AUTO_MODE)) ||
            (s.fixedMode && t.has(Feature.FIXED_MODE))
    }

    fun syncWatcher(ctx: Context, s: Store) {
        val i = Intent(ctx, GameWatcherService::class.java)
        try {
            if (watcherNeeded(ctx, s)) ctx.startForegroundService(i) else ctx.stopService(i)
        } catch (e: Exception) { }
    }

    fun alert(ctx: Context, id: Int, title: String, text: String) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("pc_alert", "Peringatan", NotificationManager.IMPORTANCE_HIGH)
        )
        val pi = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        nm.notify(
            id,
            Notification.Builder(ctx, "pc_alert")
                .setContentTitle(title).setContentText(text)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentIntent(pi).setAutoCancel(true).build()
        )
    }

    @Suppress("DEPRECATION")
    fun hasUsageAccess(ctx: Context): Boolean {
        val ao = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun notification(ctx: Context, text: String): Notification {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("pc", "Performance Control", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(ctx, "pc")
            .setContentTitle("Performance Control")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
    }
}

object Crosshair {
    val styles = listOf("Plus", "Titik", "Lingkaran", "Plus + celah")
    val colorNames = listOf("Merah", "Hijau", "Putih", "Cyan", "Kuning")
    val colors = listOf(Color.RED, Color.GREEN, Color.WHITE, Color.CYAN, Color.YELLOW)
}

class CrosshairView(ctx: Context, private val style: Int, col: Int) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = col
        strokeWidth = 2f * ctx.resources.displayMetrics.density
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - paint.strokeWidth
        when (style) {
            0 -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(cx - r, cy, cx + r, cy, paint)
                c.drawLine(cx, cy - r, cx, cy + r, paint)
            }
            1 -> {
                paint.style = Paint.Style.FILL
                c.drawCircle(cx, cy, maxOf(r / 4f, 3f), paint)
            }
            2 -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(cx, cy, r, paint)
                paint.style = Paint.Style.FILL
                c.drawCircle(cx, cy, maxOf(r / 8f, 2f), paint)
            }
            else -> {
                paint.style = Paint.Style.STROKE
                val g = r / 3f
                c.drawLine(cx - r, cy, cx - g, cy, paint)
                c.drawLine(cx + g, cy, cx + r, cy, paint)
                c.drawLine(cx, cy - r, cx, cy - g, paint)
                c.drawLine(cx, cy + g, cx, cy + r, paint)
            }
        }
    }
}
