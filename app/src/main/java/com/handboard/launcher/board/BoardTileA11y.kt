package com.handboard.launcher.board

import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper

/** Pure rules of the screen reader support. No Android types. */
object BoardA11yRules {
    /** What is spoken for a tile. */
    fun spoken(label: String): String = label.trim().ifEmpty { "App without a name" }

    /** The layer the screen reader may use: the topmost one that fills the screen (-1 when there is none). Everything below it is hidden. */
    fun activeLayer(fillsScreen: List<Boolean>): Int = fillsScreen.lastIndexOf(true)
}

/** Screen reader nodes for tiles that a view draws itself: one labelled button per tile. [tiles] gives the boxes of the last drawing. */
class BoardTileA11y(private val host: View, private val tiles: () -> List<Pair<RectF, BoardApp>>, private val onClick: (BoardApp) -> Unit) : ExploreByTouchHelper(host) {
    private var known: List<String> = emptyList()

    /** Call after drawing: tells the screen reader when the tiles changed. */
    fun drawn() {
        val now = tiles().map { it.second.pkg }
        if (now != known) { known = now; host.post { invalidateRoot() } }
    }

    override fun getVirtualViewAt(x: Float, y: Float): Int = tiles().indexOfFirst { it.first.contains(x, y) }.let { if (it >= 0) it else INVALID_ID }
    override fun getVisibleVirtualViews(ids: MutableList<Int>) { for (i in tiles().indices) ids.add(i) }
    override fun onPopulateNodeForVirtualView(id: Int, node: AccessibilityNodeInfoCompat) {
        val t = tiles().getOrNull(id)
        val r = Rect(0, 0, 1, 1); t?.first?.round(r)
        node.contentDescription = BoardA11yRules.spoken(t?.second?.label ?: "")
        node.className = "android.widget.Button"
        node.isClickable = true; node.isFocusable = true
        node.setBoundsInParent(r)
        node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
    }
    override fun onPerformActionForVirtualView(id: Int, action: Int, args: Bundle?): Boolean {
        val app = tiles().getOrNull(id)?.second ?: return false
        if (action != AccessibilityNodeInfoCompat.ACTION_CLICK) return false
        onClick(app); return true
    }

    companion object {
        /** While a window fills the screen, what lies under it is out of reach for the screen reader. */
        fun keepModal(root: ViewGroup) {
            fun update() {
                val kids = (0 until root.childCount).map { root.getChildAt(it) }
                val top = BoardA11yRules.activeLayer(kids.map { k -> k !is BoardWidgetLayer && k.layoutParams.let { it.width == ViewGroup.LayoutParams.MATCH_PARENT && it.height == ViewGroup.LayoutParams.MATCH_PARENT } })
                kids.forEachIndexed { i, k ->
                    val mode = if (i < top) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else if (i == 0) View.IMPORTANT_FOR_ACCESSIBILITY_YES else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    if (k.importantForAccessibility != mode) k.importantForAccessibility = mode
                    (k as? BoardLauncherView)?.covered = i < top
                }
            }
            root.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
                override fun onChildViewAdded(parent: View?, child: View?) = update()
                override fun onChildViewRemoved(parent: View?, child: View?) = update()
            })
            update()
        }
    }
}
