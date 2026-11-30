package id.mizzxproject.gameboost

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import java.io.File

data class AppItem(val label: String, val pkg: String)

data class Stats(
    val ramUsedMb: Long, val ramTotalMb: Long,
    val storUsedGb: Float, val storTotalGb: Float,
    val battPct: Int, val tempC: Float, val charging: Boolean,
    val voltageMv: Int, val health: String, val tech: String, val currentMa: Int
)

object Booster {

    fun stats(ctx: Context): Stats {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val sf = StatFs(Environment.getDataDirectory().path)
        val gb = 1_073_741_824f
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val st = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val health = when (b?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Baik"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Terlalu panas"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Rusak"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Tegangan berlebih"
            BatteryManager.BATTERY_HEALTH_COLD -> "Dingin"
            else -> "Tidak diketahui"
        }
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val cur = Math.abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)) / 1000
        return Stats(
            ramUsedMb = (mi.totalMem - mi.availMem) / 1_048_576,
            ramTotalMb = mi.totalMem / 1_048_576,
            storUsedGb = (sf.totalBytes - sf.availableBytes) / gb,
            storTotalGb = sf.totalBytes / gb,
            battPct = level * 100 / scale,
            tempC = (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f,
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING ||
                st == BatteryManager.BATTERY_STATUS_FULL,
            voltageMv = b?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0,
            health = health,
            tech = b?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "-",
            currentMa = cur
        )
    }

    fun chipset(): String = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE

    /** Frekuensi tiap core (MHz). -1 jika tidak bisa dibaca / core nonaktif. */
    fun cpuFreqsMhz(): List<Int> {
        val n = Runtime.getRuntime().availableProcessors()
        return (0 until n).map { i ->
            try {
                File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                    .readText().trim().toInt() / 1000
            } catch (e: Exception) { -1 }
        }
    }

    fun installedApps(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    fun killApp(ctx: Context, pkg: String) {
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg)
    }

    fun cleanBackground(ctx: Context, keepPkg: String?): Int {
        val pm = ctx.packageManager
        var count = 0
        for (app in installedApps(ctx)) {
            if (app.pkg == keepPkg) continue
            val isSystem = try {
                pm.getApplicationInfo(app.pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM != 0
            } catch (e: Exception) { true }
            if (isSystem) continue
            killApp(ctx, app.pkg)
            count++
        }
        return count
    }

    // ---------- Jangan Ganggu ----------
    fun hasDndAccess(ctx: Context): Boolean =
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .isNotificationPolicyAccessGranted

    fun setDnd(ctx: Context, on: Boolean) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) return
        nm.setInterruptionFilter(
            if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL
        )
    }

    fun dndSettingsIntent() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // ---------- Kecerahan ----------
    fun canWriteSettings(ctx: Context) = Settings.System.canWrite(ctx)

    fun writeSettingsIntent(ctx: Context) =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun setBrightness(ctx: Context, pct: Int) {
        val r = ctx.contentResolver
        Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(r, Settings.System.SCREEN_BRIGHTNESS, pct.coerceIn(1, 100) * 255 / 100)
    }

    fun setAutoBrightness(ctx: Context) {
        Settings.System.putInt(
            ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        )
    }

    fun overlayIntent(ctx: Context) =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // ---------- Profil ----------
    fun applyProfile(ctx: Context, profile: String, keepPkg: String?): String {
        val notes = StringBuilder()
        if (!hasDndAccess(ctx)) notes.append(" (izin Jangan Ganggu belum diberikan)")
        if (!canWriteSettings(ctx)) notes.append(" (izin ubah kecerahan belum diberikan)")
        return when (profile) {
            "gaming" -> {
                val n = cleanBackground(ctx, keepPkg)
                setDnd(ctx, true)
                "Profil Gaming aktif: $n aplikasi dihentikan.$notes"
            }
            "balanced" -> {
                setDnd(ctx, false)
                if (canWriteSettings(ctx)) setAutoBrightness(ctx)
                "Profil Seimbang aktif.$notes"
            }
            else -> {
                val n = cleanBackground(ctx, keepPkg)
                setDnd(ctx, false)
                if (canWriteSettings(ctx)) setBrightness(ctx, 25)
                "Profil Hemat aktif: $n aplikasi dihentikan, kecerahan 25%.$notes"
            }
        }
    }

    fun launch(ctx: Context, pkg: String) {
        ctx.packageManager.getLaunchIntentForPackage(pkg)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?.let { ctx.startActivity(it) }
    }
}
