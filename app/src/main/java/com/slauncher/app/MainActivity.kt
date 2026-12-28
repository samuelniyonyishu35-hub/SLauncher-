package com.slauncher.app

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {
    private val background = Color.rgb(12, 20, 29)
    private val surface = Color.rgb(27, 39, 52)
    private val accent = Color.rgb(119, 205, 194)
    private val textPrimary = Color.rgb(245, 247, 250)
    private val textSecondary = Color.rgb(171, 184, 197)
    private lateinit var root: LinearLayout
    private var showingDrawer = false
    private var downY = 0f
    private var downX = 0f
    private var allApps: List<LaunchableApp> = emptyList()

    private data class LaunchableApp(
        val label: String,
        val packageName: String,
        val icon: android.graphics.drawable.Drawable
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background
        window.decorView.systemUiVisibility = 0
        allApps = loadApps()
        showHome()
    }

    override fun onResume() {
        super.onResume()
        allApps = loadApps()
    }

    private fun loadApps(): List<LaunchableApp> {
        val pm = packageManager
        return try {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .asSequence()
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .filter { it.packageName != packageName }
                .map {
                    LaunchableApp(
                        pm.getApplicationLabel(it).toString(),
                        it.packageName,
                        pm.getApplicationIcon(it)
                    )
                }
                .sortedBy { it.label.lowercase(Locale.getDefault()) }
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun baseLayout(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(17, 29, 42), Color.rgb(9, 16, 25))
            )
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    private fun showHome() {
        showingDrawer = false
        root = baseLayout()
        root.gravity = Gravity.CENTER_HORIZONTAL

        val top = TextView(this).apply {
            text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
                .replaceFirstChar { it.uppercase() }
            textSize = 14f
            setTextColor(textSecondary)
            gravity = Gravity.CENTER
        }
        root.addView(top, matchWidth(dp(34)))

        val clock = TextView(this).apply {
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            textSize = 64f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setTextColor(textPrimary)
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(4))
        }
        root.addView(clock, matchWidth(dp(88)))

        val greeting = TextView(this).apply {
            text = "Your space. Your style."
            textSize = 14f
            setTextColor(textSecondary)
            gravity = Gravity.CENTER
        }
        root.addView(greeting, matchWidth(dp(34)))

        val spacer = View(this)
        root.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))

        val section = TextView(this).apply {
            text = "FAVORITES"
            textSize = 11f
            letterSpacing = 0.16f
            setTextColor(textSecondary)
            setPadding(dp(4), 0, 0, dp(12))
        }
        root.addView(section, matchWidth(dp(28)))

        val favorites = allApps.take(4)
        val favoriteRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
            background = rounded(surface, 28)
        }
        favorites.forEach { app ->
            favoriteRow.addView(appTile(app, compact = true), LinearLayout.LayoutParams(0, dp(82), 1f))
        }
        if (favorites.isEmpty()) {
            favoriteRow.addView(label("No apps found", 13f, textSecondary))
        }
        root.addView(favoriteRow, matchWidth(dp(94)))

        val hint = TextView(this).apply {
            text = "Swipe up to open apps"
            textSize = 12f
            setTextColor(textSecondary)
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(4))
        }
        root.addView(hint, matchWidth(dp(42)))

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.y
                    downX = event.x
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dy = downY - event.y
                    val dx = abs(downX - event.x)
                    if (dy > dp(65) && dy > dx) showDrawer()
                    true
                }
                else -> true
            }
        }
        setContentView(root)
    }

    private fun showDrawer(query: String = "") {
        showingDrawer = true
        root = baseLayout()

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = label("Applications", 26f, textPrimary, true)
        heading.addView(title, LinearLayout.LayoutParams(0, dp(52), 1f))
        val close = label("×", 30f, textSecondary).apply {
            gravity = Gravity.CENTER
            setOnClickListener { showHome() }
        }
        heading.addView(close, LinearLayout.LayoutParams(dp(44), dp(52)))
        root.addView(heading, matchWidth(dp(56)))

        val search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(textSecondary)
            setTextColor(textPrimary)
            textSize = 15f
            singleLine = true
            setPadding(dp(16), 0, dp(16), 0)
            background = rounded(surface, 18)
            setText(query)
        }
        root.addView(search, matchWidth(dp(52)))

        val count = label("${allApps.size} apps", 12f, textSecondary).apply {
            setPadding(dp(4), dp(16), 0, dp(8))
        }
        root.addView(count, matchWidth(dp(38)))

        val scroll = ScrollView(this)
        val grid = GridLayout(this).apply {
            columnCount = 4
            useDefaultMargins = false
        }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        fun populate(filter: String) {
            grid.removeAllViews()
            val matches = allApps.filter { it.label.contains(filter, ignoreCase = true) }
            count.text = "${matches.size} apps"
            matches.forEach { app ->
                val tile = appTile(app, compact = false)
                grid.addView(tile, GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(104)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(2), dp(4), dp(2), dp(4))
                })
            }
        }
        populate(query)
        search.addTextChangedListener(SimpleTextWatcher { populate(it) })

        val bottomHint = label("Swipe down to return home", 12f, textSecondary).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        root.addView(bottomHint, matchWidth(dp(34)))

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downY = event.y; downX = event.x; true }
                MotionEvent.ACTION_UP -> {
                    val dy = event.y - downY
                    val dx = abs(event.x - downX)
                    if (dy > dp(65) && dy > dx) showHome()
                    true
                }
                else -> true
            }
        }
        setContentView(root)
        search.requestFocus()
    }

    private fun appTile(app: LaunchableApp, compact: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(5), dp(3), dp(5))
            val icon = android.widget.ImageView(this@MainActivity).apply {
                setImageDrawable(app.icon)
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            }
            addView(icon, LinearLayout.LayoutParams(dp(if (compact) 38 else 42), dp(if (compact) 38 else 42)))
            val name = TextView(this@MainActivity).apply {
                text = app.label
                textSize = if (compact) 10f else 11f
                setTextColor(textPrimary)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, 0)
            }
            addView(name, matchWidth(dp(24)))
            setOnClickListener {
                val intent = packageManager.getLaunchIntentForPackage(app.packageName)
                if (intent != null) {
                    try { startActivity(intent) }
                    catch (_: Exception) { Toast.makeText(this@MainActivity, "Unable to open app", Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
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
            setStroke(dp(1), Color.argb(35, 255, 255, 255))
        }

    private fun matchWidth(height: Int) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
