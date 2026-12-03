package com.trainwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Never fetches on its own: it only redraws from the cache. The refresh button is the only thing that calls the API. */
class TrainWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = ids.forEach { Widgets.update(ctx, mgr, it) }
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, o: Bundle) = Widgets.update(ctx, mgr, id)
    override fun onDeleted(ctx: Context, ids: IntArray) = ids.forEach { Store.delete(ctx, it) }
    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action == Widgets.ACTION_REFRESH) {
            Store.setBusy(ctx, true)
            Widgets.updateAll(ctx)
            Refresh.now(ctx)
        }
    }
}
