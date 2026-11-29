package id.mizzxproject.gameboost

import android.content.Context

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("gb", Context.MODE_PRIVATE)

    val games: Set<String> get() = HashSet(p.getStringSet("games", emptySet()) ?: emptySet())

    fun toggleGame(pkg: String) {
        val s = HashSet(games)
        if (!s.add(pkg)) s.remove(pkg)
        p.edit().putStringSet("games", s).apply()
    }

    var cleanRam: Boolean
        get() = p.getBoolean("clean", true)
        set(v) { p.edit().putBoolean("clean", v).apply() }

    var dnd: Boolean
        get() = p.getBoolean("dnd", true)
        set(v) { p.edit().putBoolean("dnd", v).apply() }

    val boostCount: Int get() = p.getInt("count", 0)
    val totalKilled: Int get() = p.getInt("killed", 0)
    val lastFreed: Int get() = p.getInt("freed", 0)

    fun addBoost(killed: Int, freedMb: Int) {
        p.edit().putInt("count", boostCount + 1)
            .putInt("killed", totalKilled + killed)
            .putInt("freed", freedMb).apply()
    }
}
