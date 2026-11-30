package id.mizzxproject.gameboost

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widget layar utama: ketuk untuk Boost. */
class BoostWidget : AppWidgetProvider() {
    companion object {
        const val ACTION = "id.mizzxproject.gameboost.WIDGET_BOOST"

        fun render(ctx: Context, mgr: AppWidgetManager, ids: IntArray, title: String, sub: String) {
            val pi = PendingIntent.getBroadcast(
                ctx, 0, Intent(ctx, BoostWidget::class.java).setAction(ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val v = RemoteViews(ctx.packageName, R.layout.widget_boost)
                v.setTextViewText(R.id.wTitle, title)
                v.setTextViewText(R.id.wSub, sub)
                v.setOnClickPendingIntent(R.id.wRoot, pi)
                mgr.updateAppWidget(id, v)
            }
        }
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        render(ctx, mgr, ids, "Boost", "Ketuk untuk bersihkan RAM")
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action != ACTION) return
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, BoostWidget::class.java))
        if (!License.isValid(ctx)) {
            render(ctx, mgr, ids, "Boost", "Login dulu di app")
            return
        }
        render(ctx, mgr, ids, "Memproses...", "")
        val pending = goAsync()
        Thread {
            val sub = try {
                "RAM bebas ${Perf.quickBoost(ctx, Store(ctx)).second} MB"
            } catch (e: Exception) { "Gagal" }
            render(ctx, mgr, ids, "Boost", sub)
            pending.finish()
        }.start()
    }
}
