package id.mizzxproject.gameboost

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.widget.Toast
import androidx.core.app.ServiceCompat

/** Mendeteksi game yang dibuka (Usage Access) -> Mode Gaming Otomatis; juga Mode Performa Tetap. */
class GameWatcherService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private var current: String? = null
    private var activeGame: String? = null
    private var lastClean = 0L
    private lateinit var store: Store

    private val loop = object : Runnable {
        override fun run() { poll(); handler.postDelayed(this, 1500) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        ServiceCompat.startForeground(
            this, 2, Svc.notification(this, "Mode gaming otomatis / performa tetap aktif"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        store = Store(this)
        if (!store.autoMode && !store.fixedMode) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (store.fixedMode) {
            if (wake == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "pc:fixed").apply {
                    setReferenceCounted(false)
                    acquire(6 * 60 * 60 * 1000L)
                }
            }
            DisplayCtl.lockMax(this)
        } else {
            releaseWake()
        }
        handler.removeCallbacks(loop)
        handler.post(loop)
        return START_STICKY
    }

    private fun releaseWake() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
    }

    private fun toast(msg: String) = handler.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

    private fun poll() {
        val now = System.currentTimeMillis()
        val fg = foreground(now)
        if (fg != null && fg != current) {
            current = fg
            onForegroundChanged(fg)
        }
        if (store.fixedMode && now - lastClean > 60_000) {
            lastClean = now
            val keep = activeGame ?: current
            Thread { Booster.cleanBackground(this, keep) }.start()
        }
    }

    private fun foreground(now: Long): String? {
        val um = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val ev = um.queryEvents(now - 5000, now)
        val e = UsageEvents.Event()
        var last: String? = null
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) last = e.packageName
        }
        return last
    }

    private fun onForegroundChanged(pkg: String) {
        if (pkg == packageName || pkg.contains("systemui")) return
        if (store.autoMode && pkg in store.autoGames) {
            if (activeGame != pkg) enterGame(pkg)
        } else if (activeGame != null) {
            exitGame()
        }
    }

    private fun enterGame(pkg: String) {
        activeGame = pkg
        Thread {
            val n = Booster.cleanBackground(this, pkg)
            Booster.setDnd(this, true)
            if (store.autoRefresh) DisplayCtl.lockMax(this)
            toast("Mode gaming otomatis aktif ($n aplikasi dihentikan)")
        }.start()
    }

    private fun exitGame() {
        activeGame = null
        Booster.setDnd(this, false)
        if (!store.fixedMode && store.autoRefresh) DisplayCtl.reset(this)
        toast("Mode gaming otomatis selesai")
    }

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        releaseWake()
        super.onDestroy()
    }
}
