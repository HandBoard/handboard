package com.handboard.launcher.board

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Process

/** A shortcut of another app on the home: a web page, a chat, a place. It is saved, moved and dragged like an app. */
class ShortcutItem(val pkg: String, val id: String, override val label: String, val icon: Drawable) : BoardItem() {
    val token: String get() = BoardPinRequests.token(pkg, id)
}

/** What the system knows about pinned shortcuts. Only the default launcher may ask; everything here is quiet when it is not. */
class BoardPinnedShortcuts(private val ctx: Context) {
    private val apps get() = ctx.getSystemService(LauncherApps::class.java)
    private val me = Process.myUserHandle()

    /** The pinned shortcuts by token, or null when they cannot be read now. */
    fun pinned(): Map<String, ShortcutInfo>? {
        val la = apps ?: return null
        return try {
            if (!la.hasShortcutHostPermission()) null
            else la.getShortcuts(LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED), me).orEmpty().associateBy { BoardPinRequests.token(it.`package`, it.id) }
        } catch (e: SecurityException) { null } catch (e: IllegalStateException) { null }
    }

    fun icon(info: ShortcutInfo): Drawable =
        runCatching { apps?.getShortcutIconDrawable(info, ctx.resources.displayMetrics.densityDpi) }.getOrNull() ?: appIcon(info.`package`)

    private fun appIcon(pkg: String): Drawable = runCatching { ctx.packageManager.getApplicationIcon(pkg) }.getOrDefault(ctx.packageManager.defaultActivityIcon)

    fun name(info: ShortcutInfo): String = (info.shortLabel ?: info.longLabel)?.toString()?.takeIf { it.isNotBlank() } ?: info.`package`

    fun item(info: ShortcutInfo, names: Map<String, String>): ShortcutItem =
        ShortcutItem(info.`package`, info.id, BoardPinRequests.label(names, BoardPinRequests.token(info.`package`, info.id), name(info)), icon(info))

    /** Stands in while the system cannot tell about the shortcut (the phone just started, another launcher is the default). */
    fun placeholder(token: String, names: Map<String, String>): ShortcutItem? {
        val p = BoardPinRequests.parse(token) ?: return null
        val own = runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p.pkg, 0)).toString() }.getOrDefault(p.pkg)
        return ShortcutItem(p.pkg, p.id, BoardPinRequests.label(names, token, own), appIcon(p.pkg))
    }

    fun installed(pkg: String): Boolean = runCatching { ctx.packageManager.getApplicationInfo(pkg, 0) }.isSuccess

    /** False when it could not be started. */
    fun start(item: ShortcutItem, from: Rect?): Boolean = runCatching { apps!!.startShortcut(item.pkg, item.id, from, null, me) }.isSuccess

    /** Tells the system which shortcuts of an app are still on the home. */
    fun unpin(pkg: String, keep: List<String>) { runCatching { apps?.pinShortcuts(pkg, keep, me) } }
}
