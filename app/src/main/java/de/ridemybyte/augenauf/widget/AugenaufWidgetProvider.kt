// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import de.ridemybyte.augenauf.R
import de.ridemybyte.augenauf.data.AppStateStore
import kotlinx.coroutines.runBlocking

/** Großes Widget: nächste Aufstehzeit. */
class AugenaufWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            try {
                val state = runBlocking { AppStateStore(context).get() }
                val next = state.patterns
                    .filter { it.aktivAm(java.time.LocalDate.now()) }
                    .sortedBy { it.sollLocalTime() }
                    .firstOrNull()
                if (next != null) {
                    views.setTextViewText(R.id.widget_pattern, "Augenauf")
                    views.setTextViewText(R.id.widget_time, next.sollZeit)
                    views.setTextViewText(R.id.widget_name, next.name)
                } else {
                    views.setTextViewText(R.id.widget_pattern, "Augenauf")
                    views.setTextViewText(R.id.widget_time, "– –:– –")
                    views.setTextViewText(R.id.widget_name, "Kein Muster")
                }
            } catch (_: Exception) {}
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {}

    override fun onEnabled(context: Context) {}

    override fun onDisabled(context: Context) {}

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // Keine anderen Intents akzeptieren — Widget wird beim App-Start aktualisiert
    }
}
