package id.mizzxproject.gameboost

import android.content.Context

object Perf {
    /** Skor 0-100 dari RAM kosong (50%), suhu (35%) dan baterai (15%). */
    fun score(s: Stats): Int {
        val ramFree = 100 - (s.ramUsedMb * 100 / s.ramTotalMb.coerceAtLeast(1)).toInt()
        val temp = when {
            s.tempC <= 34f -> 100
            s.tempC >= 45f -> 0
            else -> ((45f - s.tempC) / 11f * 100).toInt()
        }
        return (ramFree.coerceIn(0, 100) * 0.5 + temp * 0.35 + s.battPct * 0.15).toInt().coerceIn(0, 100)
    }

    fun label(score: Int) = when {
        score >= 80 -> "Prima"
        score >= 60 -> "Baik"
        score >= 40 -> "Cukup"
        else -> "Berat"
    }

    /** Bersihkan RAM saja (dipakai tombol Beranda, tile, widget). Panggil dari thread background. */
    fun quickBoost(ctx: Context, store: Store): Pair<Int, Int> {
        val before = Booster.stats(ctx).ramUsedMb
        val n = Booster.cleanBackground(ctx, null)
        Thread.sleep(800)
        val freed = maxOf(0L, before - Booster.stats(ctx).ramUsedMb).toInt()
        store.addBoost(n, freed)
        return n to freed
    }
}
