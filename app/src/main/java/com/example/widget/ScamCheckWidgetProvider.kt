package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

enum class PinWidgetResult {
    REQUESTED,
    UNSUPPORTED
}

/**
 * Simple, dependency-free 2-button Home screen widget so parents can launch
 * a Screenshot or Clipboard scam check in a single tap.
 */
class ScamCheckWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val ACTION_PICK_SCREENSHOT = "com.soloprono.scamcheck.ACTION_PICK_SCREENSHOT"
        const val ACTION_CHECK_CLIPBOARD = "com.soloprono.scamcheck.ACTION_CHECK_CLIPBOARD"

        private const val REQ_HOME = 1001
        private const val REQ_SCREENSHOT = 1002
        private const val REQ_CLIPBOARD = 1003

        fun requestPinWidget(context: Context): PinWidgetResult {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                return PinWidgetResult.UNSUPPORTED
            }
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) {
                return PinWidgetResult.UNSUPPORTED
            }
            val provider = ComponentName(context, ScamCheckWidgetProvider::class.java)
            val accepted = runCatching {
                manager.requestPinAppWidget(provider, null, null)
            }.getOrDefault(false)
            return if (accepted) PinWidgetResult.REQUESTED else PinWidgetResult.UNSUPPORTED
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_scamcheck)

            val homeIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val screenshotIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_PICK_SCREENSHOT
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val clipboardIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_CHECK_CLIPBOARD
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

            views.setOnClickPendingIntent(
                R.id.widget_header,
                PendingIntent.getActivity(context, REQ_HOME, homeIntent, pendingFlags)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_screenshot,
                PendingIntent.getActivity(context, REQ_SCREENSHOT, screenshotIntent, pendingFlags)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_clipboard,
                PendingIntent.getActivity(context, REQ_CLIPBOARD, clipboardIntent, pendingFlags)
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
