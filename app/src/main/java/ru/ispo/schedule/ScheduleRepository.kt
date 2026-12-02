package ru.ispo.schedule

import android.content.Context
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.net.URL
import java.util.Calendar
import java.util.Locale

 data class Lesson(val number: Int, val details: List<String>)
 data class DaySchedule(val dateLabel: String, val weekLabel: String, val lessons: List<Lesson>, val offline: Boolean)

object ScheduleRepository {
    private const val BASE = "https://polytech-shedule.ru/"
    private val buildings = listOf("Энг")
    private val fio = Regex("^[А-ЯЁ][а-яё\\-]+\\s+[А-ЯЁ]\\.(?:\\s?[А-ЯЁ]\\.)?$")

    fun get(context: Context): DaySchedule {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val group = prefs.getString("group", "26290911/3111") ?: "26290911/3111"
        val sub = prefs.getInt("sub", 0)
        val today = Calendar.getInstance()
        val dates = (0..6).map { offset -> (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) } }
        val ordered = dates.filter { it.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY }
        var offline = false
        for ((idx, date) in ordered.withIndex()) {
            val result = loadDay(context, group, sub, date)
            if (result != null && result.lessons.isNotEmpty()) {
                val dayName = listOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")[date.get(Calendar.DAY_OF_WEEK)-1]
                val prefix = if (idx == 0 && date.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) "Сегодня" else if (idx == 0) "Сегодня" else if (idx == 1) "Завтра" else dayName
                return result.copy(dateLabel = "$prefix · ${date.get(Calendar.DAY_OF_MONTH)} ${month(date.get(Calendar.MONTH))}")
            }
        }
        return DaySchedule("Ближайший учебный день", "", emptyList(), offline)
    }

    private fun month(m: Int) = listOf("января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря")[m]

    private fun loadDay(context: Context, group: String, sub: Int, date: Calendar): DaySchedule? {
        val week = estimateWeek(date)
        for (n in listOf(week, week + 1, week - 1).filter { it > 0 }) {
            val key = "html_${group}_${n}".replace(Regex("[^A-Za-z0-9_]"), "_")
            val prefs = context.getSharedPreferences("cache", Context.MODE_PRIVATE)
            val url = BASE + "render_schedule.php?week=$n&group=" + URLEncoder.encode(group, "UTF-8") + "&teacher=none"
            var html: String? = null
            var isOffline = false
            try {
                html = URL(url).openConnection().run {
                    connectTimeout = 12000; readTimeout = 12000
                    getInputStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                prefs.edit().putString(key, html).apply()
            } catch (_: Exception) {
                html = prefs.getString(key, null); isOffline = html != null
            }
            if (html == null) continue
            val doc = Jsoup.parse(html)
            for (table in doc.select("table")) {
                val headers = table.select("tr th").drop(1)
                val dayIndex = headers.indexOfFirst { th ->
                    val m = Regex("(\\d{1,2})\\.(\\d{2})").find(th.text())
                    m != null && m.groupValues[1].toInt() == date.get(Calendar.DAY_OF_MONTH) && m.groupValues[2].toInt() == date.get(Calendar.MONTH)+1
                }
                if (dayIndex < 0) continue
                val lessons = mutableListOf<Lesson>()
                for (row in table.select("tbody tr")) {
                    val cells = row.select("td")
                    if (cells.size <= dayIndex + 1) continue
                    val num = cells.firstOrNull()?.text()?.trim()?.toIntOrNull() ?: continue
                    val entries = parseCell(cells[dayIndex+1].html()).filter { entry ->
                        val match = Regex("подгр\\.?\\s*([12])", RegexOption.IGNORE_CASE).find(entry)
                        sub == 0 || match == null || match.groupValues[1].toInt() == sub
                    }
                    if (entries.isNotEmpty()) lessons += Lesson(num, entries)
                }
                val weekLabel = if (table == doc.select("table").firstOrNull()) "Числитель" else "Знаменатель"
                return DaySchedule("", weekLabel, lessons, isOffline)
            }
        }
        return null
    }

    private fun parseCell(html: String): List<String> {
        val lines = Jsoup.parse(html.replace(Regex("(?i)<br\\s*/?>"), "\\n")).text().split(Regex("\\s{2,}|\\n"))
            .map { it.trim() }.filter { it.isNotBlank() && it !in listOf("—", "-") }
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var subject = ""
        var meta = mutableListOf<String>()
        fun flush() { if (subject.isNotBlank()) result += (listOf(subject) + meta).joinToString(" · "); subject = ""; meta = mutableListOf() }
        for (line in lines) {
            when {
                line.startsWith("Ауд", true) || fio.matches(line) || buildings.contains(line) -> meta += line
                else -> { if (subject.isNotBlank()) flush(); subject = line }
            }
        }
        flush()
        return result.ifEmpty { listOf(lines.joinToString(" · ")) }
    }

    private fun estimateWeek(date: Calendar): Int {
        val year = if (date.get(Calendar.MONTH) >= Calendar.SEPTEMBER) date.get(Calendar.YEAR) else date.get(Calendar.YEAR)-1
        val first = Calendar.getInstance().apply { set(year, Calendar.SEPTEMBER, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0) }
        while (first.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) first.add(Calendar.DAY_OF_YEAR, -1)
        val days = ((date.timeInMillis - first.timeInMillis) / 86400000L).toInt()
        return maxOf(1, (days / 7) / 2 + 1)
    }
}
