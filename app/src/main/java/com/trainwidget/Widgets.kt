package com.trainwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.*

object Widgets {
    const val ACTION_REFRESH = "com.trainwidget.REFRESH"

    fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
        val (num, name) = Store.train(ctx, id) ?: return
        Geo.load(ctx)
        val o = mgr.getAppWidgetOptions(id)
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160).coerceAtLeast(100)
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160).coerceAtLeast(100)
        val cache = Store.cache(ctx, num)
        val snap = cache?.let { runCatching { Snap.parse(it.second) }.getOrNull() }
        val bmp = Render.bitmap(
            wDp = w, hDp = h, num = num, name = name, s = snap, err = Store.err(ctx, num),
            fetchedAt = cache?.first ?: 0L, busy = Store.busy(ctx), density = ctx.resources.displayMetrics.density
        )
        val rv = RemoteViews(ctx.packageName, R.layout.widget)
        rv.setImageViewBitmap(R.id.img, bmp)
        val pi = PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, TrainWidget::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.refresh, pi)
        mgr.updateAppWidget(id, rv)
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        mgr.getAppWidgetIds(ComponentName(ctx, TrainWidget::class.java)).forEach { update(ctx, mgr, it) }
    }
}

object Refresh {
    fun now(ctx: Context) {
        val r = OneTimeWorkRequestBuilder<RefreshWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("now", ExistingWorkPolicy.KEEP, r)
    }
}

class RefreshWorker(private val ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        try {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, TrainWidget::class.java))
            val now = System.currentTimeMillis()
            for (num in ids.toList().mapNotNull { Store.train(ctx, it)?.first }.toSet()) {
                val c = Store.cache(ctx, num)
                if (c != null && now - c.first < 20_000L) continue   // ignore accidental double taps
                try { Store.setCache(ctx, num, Api.live(ctx, num)); Store.setErr(ctx, num, "") }
                catch (e: Exception) { Store.setErr(ctx, num, e.message ?: "request failed") }
            }
        } finally {
            Store.setBusy(ctx, false)
            Widgets.updateAll(ctx)
        }
        return Result.success()
    }
}
