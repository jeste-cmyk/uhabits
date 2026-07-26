/*
 * Copyright (C) 2016-2025 Álinson Santos Xavier <git@axavier.org>
 *
 * This file is part of Loop Habit Tracker.
 *
 * Loop Habit Tracker is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Loop Habit Tracker is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package org.isoron.uhabits.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import org.isoron.platform.gui.toInt
import org.isoron.uhabits.HabitsApplication
import org.isoron.uhabits.R
import org.isoron.uhabits.activities.habits.list.ListHabitsActivity
import org.isoron.uhabits.core.models.Habit
import org.isoron.uhabits.core.ui.views.WidgetTheme

/**
 * Home-screen widget that shows the habits that are still pending today.
 *
 * Unlike the other widgets, this one is not tied to a specific set of habits:
 * it always reflects every active (non-archived) habit that has not yet been
 * completed today, in the order they appear in the app. It is meant as a quick
 * "what's left for me today" reminder.
 *
 * The widget shows a header (which opens the app when tapped) followed by the
 * next few pending habits. If there are more pending habits than fit, a final
 * row summarizes how many are left. When nothing is pending, it shows a short
 * "all done" message.
 */
class TodayHabitsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray
    ) {
        // Reading and computing the habit state can be expensive, so we do it
        // off the main thread to avoid blocking the UI, following the same
        // pattern used by BaseWidgetProvider.
        Thread {
            Looper.prepare()
            val app = context.applicationContext as HabitsApplication
            val habitList = app.component.habitList
            val theme = WidgetTheme()

            val pending = habitList.filter { habit ->
                !habit.isArchived && !habit.isCompletedToday()
            }

            for (widgetId in widgetIds) {
                val views = buildRemoteViews(context, pending, theme)
                manager.updateAppWidget(widgetId, views)
            }
        }.start()
    }

    private fun buildRemoteViews(
        context: Context,
        pending: List<Habit>,
        theme: WidgetTheme
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today)

        val openApp = buildOpenAppIntent(context)
        views.setOnClickPendingIntent(R.id.todayWidgetHeader, openApp)
        views.setOnClickPendingIntent(R.id.todayWidgetRoot, openApp)

        if (pending.isEmpty()) {
            views.setTextViewText(
                R.id.todayWidgetCount,
                context.getString(R.string.widget_today_all_done_short)
            )
            views.setViewVisibility(R.id.todayWidgetEmpty, View.VISIBLE)
            views.setViewVisibility(R.id.todayWidgetRows, View.GONE)
            return views
        }

        views.setTextViewText(
            R.id.todayWidgetCount,
            context.resources.getQuantityString(
                R.plurals.widget_today_pending,
                pending.size,
                pending.size
            )
        )
        views.setViewVisibility(R.id.todayWidgetEmpty, View.GONE)
        views.setViewVisibility(R.id.todayWidgetRows, View.VISIBLE)

        val shown = minOf(MAX_ROWS, pending.size)
        for (i in 0 until MAX_ROWS) {
            val row = ROW_IDS[i]
            if (i < shown) {
                val habit = pending[i]
                val color = theme.color(habit.color).toInt()
                views.setViewVisibility(row.rowId, View.VISIBLE)
                views.setTextViewText(row.nameId, habit.name)
                views.setInt(row.barId, "setColorFilter", color)
                views.setInt(row.ringId, "setColorFilter", color)
            } else {
                views.setViewVisibility(row.rowId, View.GONE)
            }
        }

        val remaining = pending.size - shown
        if (remaining > 0) {
            views.setViewVisibility(R.id.todayWidgetMore, View.VISIBLE)
            views.setTextViewText(
                R.id.todayWidgetMore,
                context.getString(R.string.widget_today_more, remaining)
            )
        } else {
            views.setViewVisibility(R.id.todayWidgetMore, View.GONE)
        }

        return views
    }

    private fun buildOpenAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, ListHabitsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private data class RowIds(
        val rowId: Int,
        val barId: Int,
        val nameId: Int,
        val ringId: Int
    )

    companion object {
        private const val MAX_ROWS = 3

        private val ROW_IDS = listOf(
            RowIds(R.id.todayWidgetRow0, R.id.todayWidgetBar0, R.id.todayWidgetName0, R.id.todayWidgetRing0),
            RowIds(R.id.todayWidgetRow1, R.id.todayWidgetBar1, R.id.todayWidgetName1, R.id.todayWidgetRing1),
            RowIds(R.id.todayWidgetRow2, R.id.todayWidgetBar2, R.id.todayWidgetName2, R.id.todayWidgetRing2)
        )
    }
}
