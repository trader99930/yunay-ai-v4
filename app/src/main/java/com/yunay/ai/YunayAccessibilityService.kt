package com.yunay.ai

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class YunayAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: YunayAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Future: hook live screen events for autonomous AI agent loop
    }

    override fun onInterrupt() {
        // Required override
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun captureScreenText(maxItems: Int = 40): String {
        val root = rootInActiveWindow ?: return "Screen empty"
        val items = mutableListOf<String>()
        collectText(root, items, maxItems)
        return items.joinToString("\n").ifBlank { "No visible text" }
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>, maxItems: Int) {
        if (node == null || out.size >= maxItems) return
        val label = node.text?.toString()?.trim()
            ?.ifBlank { node.contentDescription?.toString()?.trim() }
        if (!label.isNullOrBlank()) {
            out.add(label)
        }
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), out, maxItems)
            if (out.size >= maxItems) break
        }
    }
}
