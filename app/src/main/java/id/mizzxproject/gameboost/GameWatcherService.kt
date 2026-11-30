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
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.ServiceCompat

/**
 * Pemantau latar belakang:
 * - mencatat sesi game favorit (riwayat) dan memantau suhu/baterai (peringatan) -> Basic
 * - Mode Gaming Otomatis dan profil per game -> Pro, Performa Tetap -> Experience
 */
class GameWatcherService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private var current: String? = null
    private var activeGame: String? = null
    private var lastClean = 0L
    private var lastAlertCheck = 0L
    private var lastTempAlert = 0L
    private var lastFullAlert = 0L
    private var lastLowAlert = 0L
    private var tier = Tier.BASIC
    private var lastTierCheck = 0L
    private var crossAuto = false
    private var hzSet = false

    // sesi game
    private var sessPkg: String? = null
    private var sessStart = 0L
    private var sessBatt = 0
    private var tempSum = 0f
    private var tempN = 0
    private var lastSample = 0L

    private lateinit var store: Store

    private val loop = object : Runnable {
        override fun run() { poll(); handler.postDelayed(this, 1500) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        ServiceCompat.startForeground(
            this, 2, Svc.notification(this, "Pemantauan aktif"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        store = Store(this)
        tier = License.tier(this)
        lastTierCheck = System.currentTimeMillis()
        if (!Svc.watcherNeeded(this, store)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (tier.has(Feature.FIXED_MODE) && store.fixedMode) {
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
        if (now - lastTierCheck > 10 * 60_000L) {
            lastTierCheck = now
            val t = License.tier(this)
            if (t != tier) { tier = t; if (!Svc.watcherNeeded(this, store)) { stopSelf(); return } }
        }
        val fg = foreground(now)
        if (fg != null && fg != current) {
            current = fg
            onForegroundChanged(fg)
        }
        if (tier.has(Feature.FIXED_MODE) && store.fixedMode && now - lastClean > 60_000) {
            lastClean = now
            val keep = activeGame ?: current
            Thread { Booster.cleanBackground(this, keep) }.start()
        }
        if (sessPkg != null && now - lastSample > 15_000) {
            lastSample = now
            sampleTemp()
        }
        if (store.alertsOn && now - lastAlertCheck > 20_000) {
            lastAlertCheck = now
            checkAlerts(now)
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
        // riwayat: semua game favorit
        if (pkg in store.games) {
            if (sessPkg != pkg) { endSession(); startSession(pkg) }
        } else {
            endSession()
        }
        // mode gaming otomatis (Pro ke atas)
        if (tier.has(Feature.AUTO_MODE) && store.autoMode && pkg in store.autoGames) {
            if (activeGame != pkg) enterGame(pkg)
        } else if (activeGame != null) {
            exitGame()
        }
    }

    // ---------------------------------------------------------- sesi
    private fun startSession(pkg: String) {
        sessPkg = pkg
        sessStart = System.currentTimeMillis()
        sessBatt = Booster.stats(this).battPct
        tempSum = 0f
        tempN = 0
        lastSample = 0L
    }

    private fun sampleTemp() {
        tempSum += Booster.stats(this).tempC
        tempN++
    }

    private fun endSession() {
        val pkg = sessPkg ?: return
        sessPkg = null
        val dur = ((System.currentTimeMillis() - sessStart) / 1000).toInt()
        if (dur < 60) return
        val avg = if (tempN > 0) tempSum / tempN else 0f
        val used = (sessBatt - Booster.stats(this).battPct).coerceAtLeast(0)
        store.addSession(Session(pkg, sessStart, dur, avg, used))
    }

    // ---------------------------------------------------------- mode gaming
    private fun enterGame(pkg: String) {
        activeGame = pkg
        val prof = tier.has(Feature.GAME_PROFILE)
        val hz = if (prof) store.gpInt(pkg, "hz", 0) else 0
        val dnd = if (prof) store.gpBool(pkg, "dnd", true) else true
        val clean = if (prof) store.gpBool(pkg, "clean", true) else true
        val cross = prof && tier.has(Feature.CROSSHAIR) && store.gpBool(pkg, "cross", false)
        Thread {
            var n = 0
            if (clean) n = Booster.cleanBackground(this, pkg)
            if (dnd) Booster.setDnd(this, true)
            if (hz > 0) { DisplayCtl.set(this, hz); hzSet = true }
            else if (store.autoRefresh) { DisplayCtl.lockMax(this); hzSet = true }
            handler.post {
                if (cross && !store.crosshair && Settings.canDrawOverlays(this)) {
                    store.crosshair = true
                    crossAuto = true
                    Svc.syncOverlay(this, store)
                }
            }
            toast("Mode gaming otomatis aktif ($n aplikasi dihentikan)")
        }.start()
    }

    private fun exitGame() {
        activeGame = null
        Booster.setDnd(this, false)
        if (!(tier.has(Feature.FIXED_MODE) && store.fixedMode) && hzSet) { DisplayCtl.reset(this); hzSet = false }
        if (crossAuto) {
            crossAuto = false
            store.crosshair = false
            Svc.syncOverlay(this, store)
        }
        toast("Mode gaming otomatis selesai")
    }

    // ---------------------------------------------------------- peringatan
    private fun checkAlerts(now: Long) {
        val s = Booster.stats(this)
        if (s.tempC >= store.alertTemp && now - lastTempAlert > 5 * 60_000L) {
            lastTempAlert = now
            Svc.alert(this, 10, "Suhu tinggi", "Baterai ${s.tempC}°C. Istirahatkan HP sebentar.")
        }
        if (s.charging && s.battPct >= 100 && now - lastFullAlert > 30 * 60_000L) {
            lastFullAlert = now
            Svc.alert(this, 11, "Baterai penuh", "Cabut charger untuk menjaga kesehatan baterai.")
        }
        if (!s.charging && s.battPct <= 15 && now - lastLowAlert > 30 * 60_000L) {
            lastLowAlert = now
            Svc.alert(this, 12, "Baterai rendah", "Sisa ${s.battPct}%. Colok charger atau aktifkan profil Hemat.")
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        endSession()
        releaseWake()
        super.onDestroy()
    }
}
