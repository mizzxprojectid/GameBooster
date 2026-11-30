package id.mizzxproject.gameboost

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.ServiceCompat

class OverlayService : Service() {
    companion object { @Volatile var running = false }

    private var wm: WindowManager? = null
    private var tv: TextView? = null
    private var cross: CrosshairView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var statsOn = false
    private var fpsOn = false
    private var frames = 0

    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            frames++
            if (fpsOn) Choreographer.getInstance().postFrameCallback(this)
        }
    }
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1000) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ServiceCompat.startForeground(
            this, 1, Svc.notification(this, "Overlay aktif"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        )
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val s = Store(this)
        val t = License.tier(this)
        statsOn = s.ovStats && t.has(Feature.OVERLAY_STATS)
        fpsOn = s.ovFps && t.has(Feature.OVERLAY_FPS)
        val crossOn = s.crosshair && t.has(Feature.CROSSHAIR)
        if (!Settings.canDrawOverlays(this) || !(statsOn || fpsOn || crossOn)) {
            stopSelf()
            return START_NOT_STICKY
        }
        setupText(statsOn || fpsOn)
        setupCross(crossOn, s)
        handler.removeCallbacks(tick)
        handler.post(tick)
        Choreographer.getInstance().removeFrameCallback(frameCb)
        frames = 0
        if (fpsOn) Choreographer.getInstance().postFrameCallback(frameCb)
        running = true
        return START_STICKY
    }

    private fun flags() =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

    private fun removeSafe(v: View) { try { wm?.removeView(v) } catch (_: Exception) {} }

    private fun setupText(show: Boolean) {
        if (show && tv == null) {
            val v = TextView(this).apply {
                setTextColor(Color.WHITE)
                textSize = 11f
                setBackgroundColor(0x99000000.toInt())
                setPadding(16, 8, 16, 8)
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags(), PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.TOP or Gravity.START; x = 16; y = 100 }
            wm?.addView(v, lp)
            tv = v
        } else if (!show) {
            tv?.let { removeSafe(it) }
            tv = null
        }
    }

    private fun setupCross(show: Boolean, s: Store) {
        cross?.let { removeSafe(it) }
        cross = null
        if (!show) return
        val px = (s.crossSize * resources.displayMetrics.density).toInt()
        val lp = WindowManager.LayoutParams(
            px, px, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags(), PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        val col = Crosshair.colors[s.crossColor.coerceIn(0, Crosshair.colors.lastIndex)]
        val v = CrosshairView(this, s.crossStyle, col)
        wm?.addView(v, lp)
        cross = v
    }

    private fun refresh() {
        val parts = mutableListOf<String>()
        if (statsOn) {
            val st = Booster.stats(this)
            val f = Booster.cpuFreqsMhz().maxOrNull() ?: -1
            parts += "RAM ${st.ramUsedMb * 100 / st.ramTotalMb}%  ${st.tempC}°C  Bat ${st.battPct}%" +
                if (f > 0) "  CPU ${f}MHz" else ""
        }
        if (fpsOn) {
            parts += "FPS $frames"
            frames = 0
        }
        tv?.text = parts.joinToString("\n")
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        Choreographer.getInstance().removeFrameCallback(frameCb)
        tv?.let { removeSafe(it) }
        cross?.let { removeSafe(it) }
        tv = null
        cross = null
        running = false
        super.onDestroy()
    }
}
