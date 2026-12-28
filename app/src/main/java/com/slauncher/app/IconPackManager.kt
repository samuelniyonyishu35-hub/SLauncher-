package com.slauncher.app

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.Color
import android.content.res.XmlResourceParser
import org.xmlpull.v1.XmlPullParser

object IconPackManager {
    fun installedPacks(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME"
        )
        val found = linkedMapOf<String, String>()
        actions.forEach { action ->
            val intent = Intent(action).addCategory(Intent.CATEGORY_DEFAULT)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).forEach { info ->
                val pkg = info.activityInfo.packageName
                found[pkg] = info.loadLabel(pm).toString()
            }
        }
        return found.entries.sortedBy { it.value.lowercase() }.map { it.key to it.value }
    }

    fun loadIcon(context: Context, component: ComponentName, fallback: Drawable): Drawable {
        val packageName = context.getSharedPreferences("slauncher_settings", Context.MODE_PRIVATE)
            .getString("icon_pack", "").orEmpty()
        if (packageName.isBlank() || packageName == "builtin:system") return fallback
        if (packageName.startsWith("builtin:")) {
            val style = packageName.removePrefix("builtin:")
            val color = when (style) {
                "ios" -> Color.rgb(238, 242, 248)
                "samsung" -> Color.rgb(225, 235, 250)
                "pixel" -> Color.rgb(232, 240, 226)
                "huawei" -> Color.rgb(248, 231, 226)
                "minimal" -> Color.rgb(38, 48, 58)
                else -> Color.TRANSPARENT
            }
            val shape = GradientDrawable().apply {
                setColor(color)
                cornerRadius = when (style) {
                    "ios" -> 22f
                    "samsung" -> 30f
                    "pixel" -> 1000f
                    "huawei" -> 12f
                    else -> 1000f
                }
            }
            val foreground = fallback.constantState?.newDrawable(context.resources)?.mutate() ?: fallback
            return LayerDrawable(arrayOf(shape, foreground)).apply {
                val inset = if (style == "minimal") 0 else 5
                setLayerInset(1, inset, inset, inset, inset)
            }
        }
        return try {
            val pm = context.packageManager
            val packResources = pm.getResourcesForApplication(packageName)
            val parser = packResources.getIdentifier("appfilter", "xml", packageName)
                .takeIf { it != 0 }?.let { packResources.getXml(it) } ?: return fallback
            var drawableName: String? = null
            try {
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val componentValue = parser.getAttributeValue(null, "component")
                        if (componentValue != null && componentValue.contains(component.className)) {
                            drawableName = parser.getAttributeValue(null, "drawable")
                            if (drawableName != null) break
                        }
                    }
                    event = parser.next()
                }
            } finally {
                parser.close()
            }
            val id = drawableName?.let { packResources.getIdentifier(it, "drawable", packageName) } ?: 0
            if (id == 0) fallback else packResources.getDrawable(id, context.theme)
        } catch (_: Exception) {
            fallback
        }
    }
}
