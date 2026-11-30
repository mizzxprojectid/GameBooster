package id.mizzxproject.gameboost

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Tombol "Boost" 1 ketuk di panel Quick Settings. */
class BoostTileService : TileService() {

    override fun onStartListening() {
        setTile(Tile.STATE_INACTIVE, "Boost", "Ketuk untuk bersihkan")
    }

    override fun onClick() {
        val ctx = applicationContext
        if (!License.isValid(ctx)) {
            setTile(Tile.STATE_INACTIVE, "Boost", "Login dulu di app")
            return
        }
        setTile(Tile.STATE_ACTIVE, "Memproses...", "")
        Thread {
            val result = try {
                "-${Perf.quickBoost(ctx, Store(ctx)).second} MB"
            } catch (e: Exception) { "Gagal" }
            Handler(Looper.getMainLooper()).post { setTile(Tile.STATE_INACTIVE, "Boost", result) }
        }.start()
    }

    private fun setTile(state: Int, label: String, sub: String) {
        val t = qsTile ?: return
        t.state = state
        t.label = label
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = sub
        t.updateTile()
    }
}
