package com.slauncher.app

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {
    private val prefs: SharedPreferences by lazy { getSharedPreferences("slauncher_settings", MODE_PRIVATE) }
    private val appWidgetHost by lazy { AppWidgetHost(this, APPWIDGET_HOST_ID) }
    private lateinit var root: LinearLayout
    private lateinit var widgetContainer: LinearLayout
    private var allApps: List<LaunchableApp> = emptyList()
    private var drawerVisible = false
    private var touchStartY = 0f
    private var touchStartX = 0f

    private data class LaunchableApp(
        val label: String,
        val packageName: String,
        val component: ComponentName,
        val icon: android.graphics.drawable.Drawable
    )

    private val pageBackground: Int
        get() = if (prefs.getBoolean("light_theme", false)) Color.rgb(239, 243, 246) else Color.rgb(10, 18, 27)
    private val panelColor: Int
        get() = if (prefs.getBoolean("light_theme", false)) Color.argb(224, 255, 255, 255) else Color.argb(198, 26, 39, 53)
    private val primaryText: Int
        get() = if (prefs.getBoolean("light_theme", false)) Color.rgb(22, 32, 42) else Color.rgb(245, 248, 250)
    private val secondaryText: Int
        get() = if (prefs.getBoolean("light_theme", false)) Color.rgb(76, 89, 101) else Color.rgb(166, 181, 195)
    private val accent: Int
        get() = when (prefs.getString("accent", "teal")) {
            "blue" -> Color.rgb(115, 166, 255)
            "violet" -> Color.rgb(190, 151, 255)
            "gold" -> Color.rgb(220, 188, 120)
            else -> Color.rgb(111, 207, 190)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshApps()
        appWidgetHost.startListening()
        showHome()
    }

    override fun onResume() {
        super.onResume()
        refreshApps()
        if (::root.isInitialized && !drawerVisible) showHome()
    }

    @Deprecated("Deprecated by Android; retained for launcher back navigation")
    override fun onBackPressed() {
        if (drawerVisible) showHome() else super.onBackPressed()
    }

    override fun onDestroy() {
        appWidgetHost.stopListening()
        super.onDestroy()
    }

    private fun refreshApps() {
        val pm = packageManager
        allApps = try {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                0
            ).asSequence()
                .filter { it.activityInfo.packageName != packageName }
                .mapNotNull { info ->
                    val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
                    LaunchableApp(
                        info.loadLabel(pm).toString(),
                        info.activityInfo.packageName,
                        component,
                        IconPackManager.loadIcon(this, component, info.activityInfo.loadIcon(pm))
                    )
                }
                .distinctBy { it.component.flattenToString() }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun makeBase(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(18), dp(20), dp(16))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                if (prefs.getBoolean("light_theme", false)) Color.rgb(244, 247, 250) else Color.rgb(20, 34, 48),
                pageBackground
            )
        )
        layoutParams = ViewGroup.LayoutParams(-1, -1)
    }

    private fun showHome() {
        drawerVisible = false
        root = makeBase()
        root.setPadding(dp(18), dp(18), dp(18), dp(12))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(text("Applications", 23f, primaryText, true), LinearLayout.LayoutParams(0, dp(54), 1f))
        header.addView(actionText("Settings") { showSettings() })
        root.addView(header, fullWidth(dp(58)))

        val search = EditText(this).apply {
            hint = "Search applications"
            setHintTextColor(secondaryText)
            setTextColor(primaryText)
            textSize = 15f
            isSingleLine = true
            includeFontPadding = false
            setPadding(dp(18), 0, dp(18), 0)
            background = rounded(panelColor, 18)
        }
        root.addView(search, fullWidth(dp(52)))

        val scroll = ScrollView(this).apply { clipToPadding = false }
        val grid = GridLayout(this).apply {
            columnCount = prefs.getInt("grid_columns", 4).coerceIn(3, 6)
            useDefaultMargins = false
            setPadding(0, dp(12), 0, dp(12))
        }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        fun populate(query: String) {
            grid.removeAllViews()
            val hidden = prefs.getStringSet("hidden_packages", emptySet()).orEmpty()
            val apps = allApps.filter { it.packageName !in hidden }
                .filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
            apps.forEach { app ->
                grid.addView(appTile(app, compact = false), GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(112)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(5), dp(3), dp(5))
                })
            }
        }
        populate("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = populate(s?.toString().orEmpty())
            override fun afterTextChanged(s: Editable?) = Unit
        })
        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { touchStartY = event.y; touchStartX = event.x; true }
                MotionEvent.ACTION_UP -> {
                    val dy = touchStartY - event.y
                    if (dy > dp(58) && dy > abs(touchStartX - event.x)) showDrawer()
                    true
                }
                else -> true
            }
        }
        setContentView(root)
        applySystemBars()
    }

    private fun showDrawer(filter: String = "") {
        drawerVisible = true
        root = makeBase()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(text("Apps", 24f, primaryText, true), LinearLayout.LayoutParams(0, dp(54), 1f))
        header.addView(actionText("▦") { chooseColumns() })
        header.addView(actionText("◐") { prefs.edit().putBoolean("light_theme", !prefs.getBoolean("light_theme", false)).apply(); showDrawer() })
        header.addView(actionText("⋮") {
            android.app.AlertDialog.Builder(this).setTitle("Drawer settings")
                .setItems(arrayOf("Icon pack", "Hide applications", "Appearance and wallpaper")) { _, which ->
                    when (which) { 0 -> chooseIconPack(); 1 -> showHiddenAppsPicker(); 2 -> showSettings() }
                }.setNegativeButton("Close", null).show()
        })
        root.addView(header, fullWidth(dp(58)))

        val search = EditText(this).apply {
            hint = "Search applications"
            setHintTextColor(if (prefs.getBoolean("light_theme", false)) Color.rgb(76, 89, 101) else secondaryText)
            setTextColor(primaryText)
            textSize = 15f
            isSingleLine = true
            setPadding(dp(18), 0, dp(18), 0)
            background = rounded(panelColor, 18)
            includeFontPadding = false
            setSingleLine(true)
            setText(filter)
        }
        root.addView(search, LinearLayout.LayoutParams(-1, dp(52)).apply {
            leftMargin = dp(2); rightMargin = dp(2)
        })

        val count = text("", 12f, secondaryText).apply {
            setPadding(dp(4), dp(12), 0, dp(8))
        }
        root.addView(count, fullWidth(dp(34)))

        val scroll = ScrollView(this)
        val grid = GridLayout(this).apply {
            columnCount = prefs.getInt("grid_columns", 4).coerceIn(3, 6)
            useDefaultMargins = false
        }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        fun populate(query: String) {
            grid.removeAllViews()
            val hidden = prefs.getStringSet("hidden_packages", emptySet()).orEmpty()
            val matches = allApps.filter { it.packageName !in hidden }
                .filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
            count.text = "${matches.size} apps"
            val columns = grid.columnCount
            matches.forEach { app ->
                grid.addView(appTile(app, compact = false), GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(104)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(2), dp(4), dp(2), dp(4))
                })
            }
        }
        populate(filter)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, countValue: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, countValue: Int) = populate(s?.toString().orEmpty())
            override fun afterTextChanged(s: Editable?) = Unit
        })
        val handle = View(this).apply { background = rounded(secondaryText, 8); alpha = 0.7f }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(handle, LinearLayout.LayoutParams(dp(34), dp(4)))
        }, fullWidth(dp(24)))
        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { touchStartY = event.y; touchStartX = event.x; true }
                MotionEvent.ACTION_UP -> {
                    val dy = event.y - touchStartY
                    if (dy > dp(58) && dy > abs(event.x - touchStartX)) showHome()
                    true
                }
                else -> true
            }
        }
        setContentView(root)
        applySystemBars()
    }

    private fun restoreWidgets() {
        val ids = prefs.getStringSet("widget_ids", emptySet()).orEmpty()
        ids.forEach { raw ->
            val id = raw.toIntOrNull() ?: return@forEach
            try {
                val view = appWidgetHost.createView(this, id, AppWidgetManager.getInstance(this).getAppWidgetInfo(id) ?: return@forEach)
                view.setAppWidget(id, AppWidgetManager.getInstance(this).getAppWidgetInfo(id)!!)
                view.setOnLongClickListener {
                    appWidgetHost.deleteAppWidgetId(id)
                    val next = prefs.getStringSet("widget_ids", emptySet()).orEmpty().toMutableSet()
                    next.remove(id.toString())
                    prefs.edit().putStringSet("widget_ids", next).apply()
                    showHome()
                    true
                }
                widgetContainer.addView(view, LinearLayout.LayoutParams(-1, dp(180)).apply {
                    bottomMargin = dp(12)
                })
            } catch (_: Exception) {
                // A removed provider is skipped without breaking the home screen.
            }
        }
    }

    private fun openWidgetPicker() {
        val id = appWidgetHost.allocateAppWidgetId()
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        try {
            startActivityForResult(intent, REQUEST_PICK_WIDGET)
        } catch (_: Exception) {
            appWidgetHost.deleteAppWidgetId(id)
            Toast.makeText(this, "Widget selection is unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated by Android; retained for broad launcher compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICK_WIDGET) return
        val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (resultCode == RESULT_OK && id >= 0) {
            val ids = prefs.getStringSet("widget_ids", emptySet()).orEmpty().toMutableSet()
            ids.add(id.toString())
            prefs.edit().putStringSet("widget_ids", ids).apply()
            showHome()
        } else if (id >= 0) {
            appWidgetHost.deleteAppWidgetId(id)
        }
    }

    private fun showSettings() {
        drawerVisible = false
        root = makeBase()
        root.setPadding(dp(22), dp(22), dp(22), dp(18))
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("Settings", 28f, primaryText, true), LinearLayout.LayoutParams(0, dp(60), 1f))
        header.addView(actionText("Close") { showHome() })
        root.addView(header, fullWidth(dp(64)))
        root.addView(text("Personalize your launcher", 14f, secondaryText), fullWidth(dp(34)))

        val scroll = ScrollView(this).apply { clipToPadding = false }
        val sections = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(sections)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        settingOption(sections, "◐", "Appearance", if (prefs.getBoolean("light_theme", false)) "Light theme" else "Dark theme") {
            prefs.edit().putBoolean("light_theme", !prefs.getBoolean("light_theme", false)).apply()
            showSettings()
        }
        settingOption(sections, "◈", "Accent color", prefs.getString("accent", "teal").orEmpty()) { chooseAccent(); showSettings() }
        settingOption(sections, "▦", "App Grid", "Configure columns and icon spacing") { showGridSettings() }
        settingOption(sections, "◇", "Icon packs", prefs.getString("icon_pack", "builtin:system").orEmpty()) { chooseIconPack() }
        settingOption(sections, "▣", "Widgets", "Add and manage home widgets") { openWidgetPicker() }
        settingOption(sections, "▤", "App folders", "Create and organize folders") { manageFolders() }
        settingOption(sections, "◌", "Hidden applications", "Choose which apps appear") { showHiddenAppsPicker() }
        settingOption(sections, "▧", "Wallpaper", "Change home background") {
            try { startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) } catch (_: Exception) {}
        }
        settingOption(sections, "⌂", "Default launcher", "Android home app settings") {
            try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
        setContentView(root)
        applySystemBars()
    }

    private fun showGridSettings() {
        root = makeBase()
        root.setPadding(dp(22), dp(22), dp(22), dp(18))
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("App Grid", 28f, primaryText, true), LinearLayout.LayoutParams(0, dp(60), 1f))
        header.addView(actionText("Back") { showSettings() })
        root.addView(header, fullWidth(dp(64)))
        root.addView(text("Choose how applications are arranged.", 14f, secondaryText), fullWidth(dp(42)))

        val current = prefs.getInt("grid_columns", 4).coerceIn(3, 6)
        val options = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        (3..6).forEach { columns ->
            val option = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(12), dp(18), dp(12))
                background = rounded(panelColor, 20)
                setOnClickListener { prefs.edit().putInt("grid_columns", columns).apply(); showGridSettings() }
            }
            val preview = GridLayout(this).apply {
                columnCount = columns
                repeat(columns) {
                    addView(View(this@MainActivity).apply { background = rounded(accent, 8) },
                        ViewGroup.LayoutParams(dp(12), dp(12)))
                }
            }
            option.addView(preview, LinearLayout.LayoutParams(dp(112), dp(38)))
            val label = if (columns == current) "$columns columns  •  Selected" else "$columns columns"
            option.addView(text(label, 16f, primaryText, columns == current), LinearLayout.LayoutParams(0, dp(42), 1f))
            option.addView(text(if (columns == current) "✓" else "›", 20f, accent, true))
            options.addView(option, fullWidth(dp(66)))
            options.addView(View(this), fullWidth(dp(9)))
        }
        root.addView(options, fullWidth(-2))
        setContentView(root)
        applySystemBars()
    }

    private fun settingOption(parent: LinearLayout, glyph: String, title: String, subtitle: String, action: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = rounded(pageBackground, 16)
            setOnClickListener { action() }
        }
        row.addView(text(glyph, 22f, accent, true), LinearLayout.LayoutParams(dp(42), dp(48)))
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        labels.addView(text(title, 15f, primaryText, true))
        labels.addView(text(subtitle, 12f, secondaryText))
        row.addView(labels, LinearLayout.LayoutParams(0, dp(48), 1f))
        parent.addView(row, fullWidth(dp(64)))
        parent.addView(View(this), fullWidth(dp(6)))
    }

    private fun manageFolders() {
        val names = prefs.getStringSet("folder_names", emptySet()).orEmpty().toMutableSet()
        val choices = (listOf("Create new folder") + names.sorted()).toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("App folders")
            .setItems(choices) { _, which ->
                if (which == 0) {
                    val input = EditText(this).apply { hint = "Folder name" }
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Create folder")
                        .setView(input)
                        .setPositiveButton("Next") { _, _ ->
                            val name = input.text.toString().trim()
                            if (name.isNotBlank()) {
                                val updated = prefs.getStringSet("folder_names", emptySet()).orEmpty().toMutableSet()
                                updated.add(name)
                                prefs.edit().putStringSet("folder_names", updated).apply()
                                editFolderApps(name)
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else {
                    val name = choices[which]
                    android.app.AlertDialog.Builder(this)
                        .setTitle(name)
                        .setItems(arrayOf("Edit applications", "Delete folder")) { _, action ->
                            if (action == 0) editFolderApps(name) else {
                                val updated = prefs.getStringSet("folder_names", emptySet()).orEmpty().toMutableSet()
                                updated.remove(name)
                                prefs.edit().putStringSet("folder_names", updated).remove("folder_$name").apply()
                                showHome()
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun editFolderApps(name: String) {
        val labels = allApps.map { it.label }.toTypedArray()
        val current = prefs.getStringSet("folder_$name", emptySet()).orEmpty()
        val selected = BooleanArray(allApps.size) { allApps[it].packageName in current }
        android.app.AlertDialog.Builder(this)
            .setTitle("Apps in $name")
            .setMultiChoiceItems(labels, selected) { _, which, checked -> selected[which] = checked }
            .setPositiveButton("Save") { _, _ ->
                val packages = allApps.indices.filter { selected[it] }.map { allApps[it].packageName }.toSet()
                prefs.edit().putStringSet("folder_$name", packages).apply()
                showHome()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openFolder(name: String) {
        val packages = prefs.getStringSet("folder_$name", emptySet()).orEmpty()
        val apps = allApps.filter { it.packageName in packages }
        if (apps.isEmpty()) {
            Toast.makeText(this, "This folder is empty. Use Settings to add apps.", Toast.LENGTH_SHORT).show()
            return
        }
        val folderDialog = android.app.AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(apps.map { it.label }.toTypedArray()) { _, which ->
                val app = apps[which]
                try {
                    startActivity(Intent(Intent.ACTION_MAIN).setComponent(app.component))
                } catch (_: Exception) {
                    Toast.makeText(this, "Unable to open application", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Close", null)
            .create()
        folderDialog.setOnShowListener {
            folderDialog.window?.setDimAmount(0.68f)
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    folderDialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    folderDialog.window?.attributes = folderDialog.window?.attributes?.apply { blurBehindRadius = dp(32) }
                } catch (_: Exception) {}
            }
        }
        folderDialog.show()
    }

    private fun showHiddenAppsPicker() {
        if (allApps.isEmpty()) {
            Toast.makeText(this, "No applications found", Toast.LENGTH_SHORT).show()
            return
        }
        val hidden = prefs.getStringSet("hidden_packages", emptySet()).orEmpty()
        val labels = allApps.map { it.label }.toTypedArray()
        val selected = BooleanArray(allApps.size) { allApps[it].packageName in hidden }
        android.app.AlertDialog.Builder(this)
            .setTitle("Hide applications")
            .setMultiChoiceItems(labels, selected) { _, which, checked ->
                selected[which] = checked
            }
            .setPositiveButton("Save") { _, _ ->
                val chosen = allApps.indices.filter { selected[it] }
                    .map { allApps[it].packageName }.toSet()
                if (chosen.isEmpty()) prefs.edit().remove("hidden_packages").apply()
                else prefs.edit().putStringSet("hidden_packages", chosen).apply()
                showHome()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFavoritePicker() {
        if (allApps.isEmpty()) {
            Toast.makeText(this, "No applications found", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = allApps.map { it.label }.toTypedArray()
        val current = prefs.getStringSet("favorite_packages", emptySet()).orEmpty()
        val selected = BooleanArray(allApps.size) { index ->
            if (current.isEmpty()) index < 5 else allApps[index].packageName in current
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Choose favorite apps (up to 8)")
            .setMultiChoiceItems(labels, selected) { _, which, checked ->
                selected[which] = checked
            }
            .setPositiveButton("Save") { _, _ ->
                val chosen = allApps.indices.filter { selected[it] }.take(8)
                    .map { allApps[it].packageName }.toSet()
                if (chosen.isEmpty()) {
                    prefs.edit().remove("favorite_packages").apply()
                } else {
                    prefs.edit().putStringSet("favorite_packages", chosen).apply()
                }
                showHome()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDockPicker() {
        if (allApps.isEmpty()) {
            Toast.makeText(this, "No applications found", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = allApps.map { it.label }.toTypedArray()
        val current = prefs.getStringSet("dock_packages", emptySet()).orEmpty()
        val selected = BooleanArray(allApps.size) { index ->
            if (current.isEmpty()) index < 4 else allApps[index].packageName in current
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Choose dock apps (up to 5)")
            .setMultiChoiceItems(labels, selected) { dialog, which, checked ->
                if (checked && selected.count { it } >= 5) {
                    selected[which] = false
                    (dialog as? android.app.AlertDialog)?.listView?.setItemChecked(which, false)
                    Toast.makeText(this, "The dock supports up to 5 apps", Toast.LENGTH_SHORT).show()
                } else {
                    selected[which] = checked
                }
            }
            .setPositiveButton("Save") { _, _ ->
                val chosen = allApps.indices.filter { selected[it] }.take(5)
                    .map { allApps[it].packageName }.toSet()
                if (chosen.isEmpty()) {
                    prefs.edit().remove("dock_packages").apply()
                } else {
                    prefs.edit().putStringSet("dock_packages", chosen).apply()
                }
                showHome()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun chooseAccent() {
        val labels = arrayOf("Teal", "Blue", "Violet", "Gold")
        val values = arrayOf("teal", "blue", "violet", "gold")
        android.app.AlertDialog.Builder(this)
            .setTitle("Accent color")
            .setItems(labels) { _, which -> prefs.edit().putString("accent", values[which]).apply(); showHome() }
            .show()
    }

    private fun chooseColumns() {
        val labels = arrayOf("3 columns", "4 columns", "5 columns", "6 columns")
        android.app.AlertDialog.Builder(this)
            .setTitle("App drawer grid")
            .setItems(labels) { _, which ->
                prefs.edit().putInt("grid_columns", which + 3).apply()
                showDrawer()
            }
            .show()
    }

    private fun chooseIconPack() {
        root = makeBase()
        root.setPadding(dp(22), dp(22), dp(22), dp(18))
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("Icon packs", 28f, primaryText, true), LinearLayout.LayoutParams(0, dp(60), 1f))
        header.addView(actionText("Back") { showSettings() })
        root.addView(header, fullWidth(dp(64)))
        root.addView(text("Choose an icon appearance for your applications.", 14f, secondaryText), fullWidth(dp(42)))

        val builtIns = listOf(
            "builtin:system" to "Original system icons",
            "builtin:ios" to "iOS 26 style",
            "builtin:samsung" to "Samsung One UI style",
            "builtin:pixel" to "Google Pixel style",
            "builtin:huawei" to "Huawei EMUI style",
            "builtin:minimal" to "Minimal style"
        )
        val options = builtIns + IconPackManager.installedPacks(this).map { it.first to it.second }
        val current = prefs.getString("icon_pack", "builtin:system") ?: "builtin:system"
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        options.forEach { (key, label) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(10))
                background = rounded(panelColor, 18)
                setOnClickListener {
                    prefs.edit().putString("icon_pack", key).apply()
                    refreshApps()
                    showSettings()
                }
            }
            val preview = TextView(this).apply {
                text = when (key) {
                    "builtin:ios" -> "●"
                    "builtin:samsung" -> "▣"
                    "builtin:pixel" -> "◉"
                    "builtin:huawei" -> "◆"
                    "builtin:minimal" -> "○"
                    "builtin:system" -> "◎"
                    else -> "▦"
                }
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(accent)
                background = rounded(pageBackground, 14)
            }
            row.addView(preview, LinearLayout.LayoutParams(dp(48), dp(48)))
            row.addView(text(label, 15f, primaryText, key == current), LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                leftMargin = dp(14)
            })
            row.addView(text(if (key == current) "Selected" else "›", 13f, accent, true))
            list.addView(row, fullWidth(dp(68)))
            list.addView(View(this), fullWidth(dp(8)))
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        applySystemBars()
    }

    private fun appTile(app: LaunchableApp, compact: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(5), dp(3), dp(5))
            val iconView = ImageView(this@MainActivity).apply {
                setImageDrawable(app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val iconSize = if (compact) 38 else 44
            addView(iconView, LinearLayout.LayoutParams(dp(iconSize), dp(iconSize)))
            addView(TextView(this@MainActivity).apply {
                text = app.label
                textSize = if (compact) 10f else 11f
                setTextColor(primaryText)
                gravity = Gravity.CENTER
                maxLines = if (compact) 1 else 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(2), dp(5), dp(2), 0)
                includeFontPadding = false
            }, fullWidth(dp(25)))
            setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_MAIN).setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Unable to open application", Toast.LENGTH_SHORT).show()
                }
            }
            setOnLongClickListener {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                try { startActivity(intent) } catch (_: Exception) { }
                true
            }
        }
    }

    private fun actionText(value: String, action: () -> Unit): TextView = text(value, 12f, accent, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(8), 0, dp(8), 0)
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), if (prefs.getBoolean("light_theme", false))
                Color.argb(150, 255, 255, 255)
            else Color.argb(72, 210, 235, 245))
        }

    private fun fullWidth(height: Int) = LinearLayout.LayoutParams(-1, height)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun applySystemBars() {
        window.statusBarColor = pageBackground
        window.navigationBarColor = pageBackground
        window.decorView.systemUiVisibility = if (prefs.getBoolean("light_theme", false)) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 0x534C
        private const val REQUEST_PICK_WIDGET = 2401
    }
}
