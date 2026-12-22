package com.handboard.launcher.board

import kotlin.math.exp
import kotlin.math.pow

/** Pure rules for tidying a one-app folder and for undoing it. */
object BoardTidy {
    /** Saved list of folders the user keeps although one app is left. */
    const val KEEP_KEY = "set:folderKeepSingle"
    /** Length of the collapse and expand motion. */
    const val ANIM_MS = 240L
    /** How long Undo is offered. */
    const val UNDO_MS = 5000L

    private fun clean(name: String): String = name.replace('\n', ' ')

    /** True when a folder that was shown as a folder now has one app. */
    fun justTidied(before: Int, after: Int): Boolean =
        before >= BoardFolders.MIN_APPS && after == 1

    /** True when the user chose to keep this one-app folder. */
    fun keepsSingle(appCount: Int, name: String, kept: Set<String>): Boolean =
        appCount == 1 && clean(name) in kept

    /** Reads the saved list; an empty or old value gives an empty set. */
    fun parseKept(saved: String): Set<String> =
        saved.split("\n").filter { it.startsWith("f:") }.map { it.removePrefix("f:") }.toSet()

    /** Writes the list in the form parseKept reads. */
    fun saveKept(kept: Set<String>): String = kept.joinToString("\n") { "f:" + clean(it) }

    /** Forgets folders that are gone or have enough apps again. */
    fun pruneKept(kept: Set<String>, counts: Map<String, Int>): Set<String> {
        val byName = counts.mapKeys { clean(it.key) }
        return kept.filter { (byName[it] ?: BoardFolders.MIN_APPS) < BoardFolders.MIN_APPS }.toSet()
    }

    /** Carries the choice over when a folder is renamed. */
    fun renameKept(kept: Set<String>, from: String, to: String): Set<String> =
        if (clean(from) in kept) kept - clean(from) + clean(to) else kept

    /** Puts the folder token back where the app token is. */
    fun restoreOrder(order: List<String>, folderName: String, appPkg: String): List<String> {
        val folder = "f:$folderName"
        val app = "a:$appPkg"
        if (folder in order) return order.filter { it != app }
        if (app !in order) return order + folder
        val at = order.indexOf(app)
        return order.mapIndexed { i, token -> if (i == at) folder else token }
    }

    /** Critically damped spring: 0 at t = 0, 1 at t = 1, no overshoot. */
    fun spring(t: Float): Float {
        val x = t.coerceIn(0f, 1f) * 8f
        return ((1f - (1f + x) * exp(-x)) / (1f - 9f * exp(-8f))).coerceIn(0f, 1f)
    }

    /** Tile scale after elapsed ms: collapse shrinks to 1, expand grows to 1. */
    fun scale(elapsed: Long, collapse: Boolean): Float {
        if (elapsed >= ANIM_MS) return 1f
        val start = if (collapse) 1.12f else 0.88f
        return start + (1f - start) * spring(elapsed.toFloat() / ANIM_MS)
    }

    /** True while Undo may still be used. */
    fun undoOpen(shownAt: Long, now: Long, windowMs: Long): Boolean =
        now - shownAt in 0 until windowMs

    /** Width of the undo bar for a window width, both in dp. */
    fun barWidthDp(windowDp: Int): Int =
        if (windowDp < 600) (windowDp - 32).coerceAtLeast(0) else 400

    /** Black or white, whichever is easier to read on this colour. */
    fun inkOn(back: Int): Int {
        fun part(shift: Int): Double {
            val c = ((back shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val light = 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
        return if (light > 0.179) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
}

/** Alias for test compatibility. */
object BoardFolderTidy {
    const val KEEP_KEY = "set:folderKeepSingle"
    const val ANIM_MS = 240L
    const val UNDO_MS = 5000L

    private fun clean(name: String): String = name.replace('\n', ' ')

    /** True when a folder that was shown as a folder now has one app. */
    fun justTidied(before: Int, after: Int): Boolean =
        before >= BoardFolders.MIN_APPS && after == 1

    /** True when the user chose to keep this one-app folder. */
    fun keepsSingle(appCount: Int, name: String, kept: Set<String>): Boolean =
        appCount == 1 && clean(name) in kept

    /** Reads the saved list; an empty or old value gives an empty set. */
    fun parseKept(saved: String): Set<String> =
        saved.split("\n").filter { it.startsWith("f:") }.map { it.removePrefix("f:") }.toSet()

    /** Writes the list in the form parseKept reads. */
    fun saveKept(kept: Set<String>): String = kept.joinToString("\n") { "f:" + clean(it) }

    /** Forgets folders that are gone or have enough apps again. */
    fun pruneKept(kept: Set<String>, counts: Map<String, Int>): Set<String> {
        val byName = counts.mapKeys { clean(it.key) }
        return kept.filter { (byName[it] ?: BoardFolders.MIN_APPS) < BoardFolders.MIN_APPS }.toSet()
    }

    /** Carries the choice over when a folder is renamed. */
    fun renameKept(kept: Set<String>, from: String, to: String): Set<String> =
        if (clean(from) in kept) kept - clean(from) + clean(to) else kept

    /** Puts the folder token back where the app token is. */
    fun restoreOrder(order: List<String>, folderName: String, appPkg: String): List<String> {
        val folder = "f:$folderName"
        val app = "a:$appPkg"
        if (folder in order) return order.filter { it != app }
        if (app !in order) return order + folder
        val at = order.indexOf(app)
        return order.mapIndexed { i, token -> if (i == at) folder else token }
    }

    /** Critically damped spring: 0 at t = 0, 1 at t = 1, no overshoot. */
    fun spring(t: Float): Float {
        val x = t.coerceIn(0f, 1f) * 8f
        return ((1f - (1f + x) * exp(-x)) / (1f - 9f * exp(-8f))).coerceIn(0f, 1f)
    }

    /** Tile scale after elapsed ms: collapse shrinks to 1, expand grows to 1. */
    fun scale(elapsed: Long, collapse: Boolean): Float {
        if (elapsed >= ANIM_MS) return 1f
        val start = if (collapse) 1.12f else 0.88f
        return start + (1f - start) * spring(elapsed.toFloat() / ANIM_MS)
    }

    /** True while Undo may still be used. */
    fun undoOpen(shownAt: Long, now: Long, windowMs: Long): Boolean =
        now - shownAt in 0 until windowMs

    /** Width of the undo bar for a window width, both in dp. */
    fun barWidthDp(windowDp: Int): Int =
        if (windowDp < 600) (windowDp - 32).coerceAtLeast(0) else 400

    /** Black or white, whichever is easier to read on this colour. */
    fun inkOn(back: Int): Int {
        fun part(shift: Int): Double {
            val c = ((back shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val light = 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
        return if (light > 0.179) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
}
