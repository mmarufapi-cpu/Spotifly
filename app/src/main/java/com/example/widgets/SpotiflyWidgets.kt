package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.playback.PlaybackSnapshot
import com.example.playback.SpotiflyPlaybackBridge

class SpotiflyWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        SpotiflyPlaybackBridge.dispatchAction(context, action)
    }
}

object SpotiflyWidgetUpdater {
    private val providers = listOf(
        1 to WidgetPillMiniProvider::class.java,
        2 to WidgetRedWaveProvider::class.java,
        3 to WidgetCircleGlowProvider::class.java,
        4 to WidgetGreenSquareProvider::class.java,
        5 to WidgetPhotoSquareProvider::class.java,
        6 to WidgetBlurWideProvider::class.java,
        7 to WidgetLongPillProvider::class.java,
    )

    fun layoutForWidget(widgetId: Int): Int = when (widgetId) {
        1 -> R.layout.widget_layout_1
        2 -> R.layout.widget_layout_2
        3 -> R.layout.widget_layout_3
        4 -> R.layout.widget_layout_4
        5 -> R.layout.widget_layout_5
        6 -> R.layout.widget_layout_6
        else -> R.layout.widget_layout_7
    }

    fun providerClassForWidget(widgetId: Int): Class<out AppWidgetProvider> =
        providers.firstOrNull { it.first == widgetId }?.second ?: WidgetPillMiniProvider::class.java

    fun updateAllWidgets(context: Context, snap: PlaybackSnapshot = SpotiflyPlaybackBridge.currentOrPersisted(context)) {
        val manager = AppWidgetManager.getInstance(context)
        for ((widgetNum, clazz) in providers) {
            val ids = manager.getAppWidgetIds(ComponentName(context, clazz))
            if (ids.isEmpty()) continue
            ids.forEach { appWidgetId ->
                updateSingleWidget(context, manager, widgetNum, appWidgetId, snap, null)
            }
        }
    }

    fun updateWidgetGroup(context: Context, widgetNum: Int, appWidgetIds: IntArray) {
        val manager = AppWidgetManager.getInstance(context)
        val snap = SpotiflyPlaybackBridge.currentOrPersisted(context)
        appWidgetIds.forEach { id ->
            updateSingleWidget(context, manager, widgetNum, id, snap, null)
        }
    }

    fun updateSingleWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetNum: Int,
        appWidgetId: Int,
        snap: PlaybackSnapshot = SpotiflyPlaybackBridge.currentOrPersisted(context),
        overrideOptions: Bundle? = null,
    ) {
        val opts = overrideOptions ?: manager.getAppWidgetOptions(appWidgetId)
        val (widthDp, heightDp) = resolveWidgetSizeDp(context, opts)
        val views = buildViews(context, widgetNum, snap, widthDp, heightDp)
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun resolveWidgetSizeDp(context: Context, opts: Bundle?): Pair<Int, Int> {
        if (opts == null) return 0 to 0
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val w = if (isLandscape) (maxW.takeIf { it > 0 } ?: minW) else (minW.takeIf { it > 0 } ?: maxW)
        val h = if (isLandscape) (minH.takeIf { it > 0 } ?: maxH) else (maxH.takeIf { it > 0 } ?: minH)
        return w to h
    }

    private fun buildViews(
        context: Context,
        widgetNum: Int,
        snap: PlaybackSnapshot,
        widthDp: Int,
        heightDp: Int,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutForWidget(widgetNum))
        val bmp = WidgetBitmapRenderer.render(context, widgetNum, snap, widthDp, heightDp)
        views.setImageViewBitmap(R.id.widget_bg_image, bmp)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            200 + widgetNum,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.btn_open, openPending)
        views.setOnClickPendingIntent(R.id.btn_play_pause, actionPending(context, 300 + widgetNum, SpotiflyPlaybackBridge.ACTION_PLAY_PAUSE))

        if (widgetNum in listOf(2, 5, 6)) {
            views.setOnClickPendingIntent(R.id.btn_prev, actionPending(context, 400 + widgetNum, SpotiflyPlaybackBridge.ACTION_PREV))
        }
        if (widgetNum in listOf(2, 5, 6, 7)) {
            views.setOnClickPendingIntent(R.id.btn_next, actionPending(context, 500 + widgetNum, SpotiflyPlaybackBridge.ACTION_NEXT))
        }
        if (widgetNum in listOf(5, 6)) {
            views.setOnClickPendingIntent(R.id.btn_like, actionPending(context, 600 + widgetNum, SpotiflyPlaybackBridge.ACTION_LIKE))
        }
        return views
    }

    private fun actionPending(context: Context, reqCode: Int, action: String): PendingIntent {
        val intent = Intent(context, SpotiflyWidgetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

abstract class BaseSpotiflyWidgetProvider(private val widgetNum: Int) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        SpotiflyWidgetUpdater.updateWidgetGroup(context, widgetNum, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        SpotiflyWidgetUpdater.updateSingleWidget(
            context = context,
            manager = appWidgetManager,
            widgetNum = widgetNum,
            appWidgetId = appWidgetId,
            overrideOptions = newOptions,
        )
    }
}

class WidgetPillMiniProvider : BaseSpotiflyWidgetProvider(1)
class WidgetRedWaveProvider : BaseSpotiflyWidgetProvider(2)
class WidgetCircleGlowProvider : BaseSpotiflyWidgetProvider(3)
class WidgetGreenSquareProvider : BaseSpotiflyWidgetProvider(4)
class WidgetPhotoSquareProvider : BaseSpotiflyWidgetProvider(5)
class WidgetBlurWideProvider : BaseSpotiflyWidgetProvider(6)
class WidgetLongPillProvider : BaseSpotiflyWidgetProvider(7)
