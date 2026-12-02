package ru.ispo.schedule

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 36, 28, 24); setBackgroundColor(0xFF101012.toInt()) }
        fun label(text: String) = TextView(this).apply { this.text = text; textSize = 15f; setTextColor(0xFFFFFFFF.toInt()); setPadding(0, 18, 0, 8) }
        root.addView(label("ISPO Schedule"))
        root.addView(label("Учебная группа"))
        val group = EditText(this).apply { setText(prefs.getString("group", "26290911/3111")); setTextColor(-1); setHintTextColor(0xFF888888.toInt()); hint = "Например, 26290911/3111"; setSingleLine(true) }
        root.addView(group)
        root.addView(label("Подгруппа"))
        val sub = Spinner(this)
        sub.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Все подгруппы", "Подгруппа 1", "Подгруппа 2"))
        sub.setSelection(prefs.getInt("sub", 0))
        root.addView(sub)
        val save = Button(this).apply { text = "Сохранить и обновить виджет" }
        root.addView(save)
        root.addView(label("Добавление виджета"))
        val help = TextView(this).apply {
            text = "Зажмите пустое место на рабочем столе → Виджеты → ISPO Schedule → перетащите виджет на экран.\n\nВремя звонков пока не задано: в исходном Scriptable-макросе массив TIMES пустой, поэтому подсветка текущей пары будет добавлена после получения точной сетки звонков."
            textSize = 13f; setTextColor(0xFFAAAAAA.toInt()); setPadding(0, 8, 0, 8)
        }
        root.addView(help)
        save.setOnClickListener {
            val g = group.text.toString().trim()
            if (g.isBlank()) { Toast.makeText(this, "Укажи группу", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            prefs.edit().putString("group", g).putInt("sub", sub.selectedItemPosition).apply()
            ScheduleWidget.refresh(this, AppWidgetManager.getInstance(this), AppWidgetManager.getInstance(this).getAppWidgetIds(ComponentName(this, ScheduleWidget::class.java)))
            Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show()
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
