package id.mizzxproject.gameboost

import android.content.Context

data class Session(val pkg: String, val start: Long, val durSec: Int, val avgTemp: Float, val battUsed: Int)

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("gb", Context.MODE_PRIVATE)

    private fun getSet(k: String): Set<String> = HashSet(p.getStringSet(k, emptySet()) ?: emptySet())
    private fun toggle(k: String, pkg: String) {
        val s = HashSet(getSet(k))
        if (!s.add(pkg)) s.remove(pkg)
        p.edit().putStringSet(k, s).apply()
    }
    private fun bool(k: String, d: Boolean = false) = p.getBoolean(k, d)
    private fun setBool(k: String, v: Boolean) { p.edit().putBoolean(k, v).apply() }
    private fun int(k: String, d: Int) = p.getInt(k, d)
    private fun setInt(k: String, v: Int) { p.edit().putInt(k, v).apply() }

    val games: Set<String> get() = getSet("games")
    val autoGames: Set<String> get() = getSet("autoGames")

    fun toggleGame(pkg: String) {
        toggle("games", pkg)
        if (pkg !in games && pkg in autoGames) toggle("autoGames", pkg)
    }
    fun toggleAuto(pkg: String) = toggle("autoGames", pkg)

    var cleanRam: Boolean get() = bool("clean", true); set(v) = setBool("clean", v)
    var dnd: Boolean get() = bool("dnd", true); set(v) = setBool("dnd", v)

    var autoMode: Boolean get() = bool("autoMode"); set(v) = setBool("autoMode", v)
    var fixedMode: Boolean get() = bool("fixedMode"); set(v) = setBool("fixedMode", v)
    var autoRefresh: Boolean get() = bool("autoRefresh", true); set(v) = setBool("autoRefresh", v)

    var ovStats: Boolean get() = bool("ovStats"); set(v) = setBool("ovStats", v)
    var ovFps: Boolean get() = bool("ovFps"); set(v) = setBool("ovFps", v)
    var crosshair: Boolean get() = bool("crosshair"); set(v) = setBool("crosshair", v)
    var crossStyle: Int get() = int("crossStyle", 0); set(v) = setInt("crossStyle", v)
    var crossSize: Int get() = int("crossSize", 36); set(v) = setInt("crossSize", v)
    var crossColor: Int get() = int("crossColor", 1); set(v) = setInt("crossColor", v)

    // tampilan
    var onboarded: Boolean get() = bool("onboarded"); set(v) = setBool("onboarded", v)
    var accentIdx: Int get() = int("accentIdx", 0); set(v) = setInt("accentIdx", v)
    var amoled: Boolean get() = bool("amoled"); set(v) = setBool("amoled", v)

    // pemantauan & peringatan
    var alertsOn: Boolean get() = bool("alertsOn", true); set(v) = setBool("alertsOn", v)
    var alertTemp: Int get() = int("alertTemp", 42); set(v) = setInt("alertTemp", v)

    // profil per game (hz: 0 = default)
    fun gpInt(pkg: String, k: String, d: Int) = p.getInt("gp_${pkg}_$k", d)
    fun setGpInt(pkg: String, k: String, v: Int) { p.edit().putInt("gp_${pkg}_$k", v).apply() }
    fun gpBool(pkg: String, k: String, d: Boolean) = p.getBoolean("gp_${pkg}_$k", d)
    fun setGpBool(pkg: String, k: String, v: Boolean) { p.edit().putBoolean("gp_${pkg}_$k", v).apply() }

    // riwayat sesi game
    fun sessions(): List<Session> = (p.getString("sessions", "") ?: "").lines().mapNotNull { l ->
        val f = l.split("|")
        if (f.size != 5) null else try {
            Session(f[0], f[1].toLong(), f[2].toInt(), f[3].toFloat(), f[4].toInt())
        } catch (e: Exception) { null }
    }

    fun addSession(s: Session) {
        val all = (sessions() + s).takeLast(200)
        p.edit().putString(
            "sessions",
            all.joinToString("\n") { "${it.pkg}|${it.start}|${it.durSec}|${it.avgTemp}|${it.battUsed}" }
        ).apply()
    }

    fun clearSessions() { p.edit().remove("sessions").apply() }

    val boostCount: Int get() = p.getInt("count", 0)
    val totalKilled: Int get() = p.getInt("killed", 0)
    val lastFreed: Int get() = p.getInt("freed", 0)

    fun addBoost(killed: Int, freedMb: Int) {
        p.edit().putInt("count", boostCount + 1)
            .putInt("killed", totalKilled + killed)
            .putInt("freed", freedMb).apply()
    }
}
