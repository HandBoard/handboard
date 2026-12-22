package com.handboard.launcher.board

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import org.xmlpull.v1.XmlPullParser

/** Finds icon packs on the device and draws their icons from the pack's own resources at runtime. */
object BoardIconPacks {
    /** Side of a loaded pack icon in px. */
    const val ICON_PX = 160

    private val ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.anddoes.launcher.THEME",
        "com.fede.launcher.THEME_ICONPACK",
        "com.gau.go.launcherex.theme"
    )

    @Volatile private var icons: Map<String, Bitmap> = emptyMap()

    /** Counts publishes; a tile cache compares it to know when to redraw. */
    @Volatile var generation = 0
        private set

    /** Pack icon for an app package, or null for the theme tile. Allocation free. */
    fun iconFor(pkg: String): Bitmap? = icons[pkg]

    /** Swaps in a new map (main thread). */
    fun publish(map: Map<String, Bitmap>) {
        icons = map
        generation++
    }

    /** Installed packs as (package, label), sorted. Call off the main thread. */
    fun list(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, String>()
        for (action in ACTIONS) {
            for (r in query(pm, Intent(action))) found.putIfAbsent(r.activityInfo.packageName, r.loadLabel(pm).toString())
        }
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (r in query(pm, main)) {
            val p = r.activityInfo.packageName
            if (p != context.packageName && p !in found && hasFilter(pm, p)) found[p] = r.loadLabel(pm).toString()
        }
        return BoardIconPackChoice.sorted(found.map { it.key to it.value })
    }

    @Suppress("DiscouragedApi")
    /** Icons of one pack for the given app packages; empty if the pack is gone or has no appfilter. Call off the main thread. */
    fun load(context: Context, packPkg: String, appPkgs: Collection<String>): Map<String, Bitmap> {
        if (packPkg.isEmpty()) return emptyMap()
        val res = try {
            context.packageManager.getResourcesForApplication(packPkg)
        } catch (e: Exception) {
            return emptyMap()
        }
        val xml = readFilter(res, packPkg) ?: return emptyMap()
        val index = BoardAppFilter.packageIndex(BoardAppFilter.parse(xml))
        val out = HashMap<String, Bitmap>()
        for (app in appPkgs) {
            val name = index[app] ?: continue
            val id = res.getIdentifier(name, "drawable", packPkg)
            if (id == 0) continue
            val d = try { res.getDrawable(id, null) } catch (e: Exception) { null } ?: continue
            out[app] = render(d)
        }
        return out
    }

    @Suppress("DEPRECATION", "DiscouragedApi")
    private fun query(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        else pm.queryIntentActivities(intent, 0)

    @Suppress("DiscouragedApi")
    private fun hasFilter(pm: PackageManager, pkg: String): Boolean = try {
        val res = pm.getResourcesForApplication(pkg)
        res.getIdentifier("appfilter", "xml", pkg) != 0 || res.assets.list("")?.contains("appfilter.xml") == true
    } catch (e: Exception) {
        false
    }

    @Suppress("DiscouragedApi")
    private fun readFilter(res: Resources, pkg: String): String? {
        try {
            res.assets.open("appfilter.xml").bufferedReader().use { return it.readText() }
        } catch (e: Exception) {
            // no asset form; try the xml resource form
        }
        val id = res.getIdentifier("appfilter", "xml", pkg)
        if (id == 0) return null
        val sb = StringBuilder()
        try {
            val p = res.getXml(id)
            try {
                var ev = p.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && p.name == "item") {
                        val c = p.getAttributeValue(null, "component")
                        val d = p.getAttributeValue(null, "drawable")
                        if (c != null && d != null && '"' !in c && '"' !in d) {
                            sb.append("<item component=\"").append(c).append("\" drawable=\"").append(d).append("\"/>")
                        }
                    }
                    ev = p.next()
                }
            } finally {
                p.close()
            }
        } catch (e: Exception) {
            // keep what was read
        }
        return sb.toString()
    }

    private fun render(d: Drawable): Bitmap {
        val b = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, ICON_PX, ICON_PX)
        d.draw(Canvas(b))
        return b
    }
}
