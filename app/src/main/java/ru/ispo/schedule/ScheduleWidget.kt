package ru.ispo.schedule

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScheduleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context, manager, ids)
    }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) refresh(context, AppWidgetManager.getInstance(context),
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, ScheduleWidget::class.java)))
    }
    companion object {
        const val ACTION_REFRESH = "ru.ispo.schedule.REFRESH"
        fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
            ids.forEach { id ->
                val loading = RemoteViews(context.packageName, R.layout.widget_schedule)
                loading.setTextViewText(R.id.lessons, "Обновляем расписание…")
                manager.updateAppWidget(id, loading)
            }
            CoroutineScope(Dispatchers.IO).launch {
                val data = runCatching { ScheduleRepository.get(context) }.getOrNull()
                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_schedule)
                    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                    val group = prefs.getString("group", "26290911/3111") ?: "26290911/3111"
                    val sub = prefs.getInt("sub", 0)
                    views.setTextViewText(R.id.title, "ISPO SCHEDULE · $group")
                    views.setTextViewText(R.id.subtitle, data?.let { "${it.dateLabel} · ${it.weekLabel}${if (sub == 0) "" else " · подгр.$sub"}" } ?: "Не удалось получить расписание")
                    val body = data?.lessons?.takeIf { it.isNotEmpty() }?.joinToString("\n\n") { lesson ->
                        "${lesson.number}.  ${lesson.details.joinToString("\n    ")}"
                    } ?: "На ближайшие дни занятий не найдено"
                    views.setTextViewText(R.id.lessons, body)
                    views.setTextViewText(R.id.footer, (if (data?.offline == true) "Офлайн · " else "Обновлено · ") + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                    val intent = Intent(context, MainActivity::class.java)
                    val pi = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    views.setOnClickPendingIntent(R.id.widget_root, pi)
                    manager.updateAppWidget(id, views)
                }
            }
        }
    }
}
