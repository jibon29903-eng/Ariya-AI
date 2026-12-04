package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.model.AccessibleUiNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional assistive AccessibilityService for ARIYA AI Advanced Mode.
 * Strict safeguards:
 * - Only operates when user explicitly enables Accessibility in Android Settings AND enables it in ARIYA.
 * - Never performs secret background actions.
 * - Instant Emergency Stop disables all node actions immediately.
 */
class AriyaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
        _lastActionStatus.value = "অ্যাসিস্টিভ সার্ভিস সংযুক্ত হয়েছে।"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Passive inspection only; never intercept passwords or trigger hidden actions.
    }

    override fun onInterrupt() {
        _lastActionStatus.value = "অ্যাসিস্টিভ সার্ভিস বিরতিতে আছে।"
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isServiceConnected.value = false
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun inspectVisibleNodes(): List<AccessibleUiNodeInfo> {
        if (_isEmergencyStopped.value) return emptyList()
        val root = rootInActiveWindow ?: return emptyList()
        val collected = mutableListOf<AccessibleUiNodeInfo>()
        collectNodes(root, collected, maxNodes = 60)
        _inspectedNodes.value = collected
        return collected
    }

    fun clickNodeByLabel(labelQuery: String): Pair<Boolean, String> {
        if (_isEmergencyStopped.value) {
            return false to "ইমার্জেন্সি স্টপ চালু আছে — কোনো স্ক্রিন অ্যাকশন চালানো হয়নি।"
        }
        val query = labelQuery.trim().lowercase()
        if (query.isEmpty()) return false to "কোন বাটন বা উপাদানে ক্লিক করতে হবে তা নির্দিষ্ট করুন।"

        val root = rootInActiveWindow
            ?: return false to "বর্তমান স্ক্রিনের উপাদানগুলো পড়া যাচ্ছে না।"

        val target = findMatchingNode(root) { node ->
            val text = node.text?.toString().orEmpty().lowercase()
            val desc = node.contentDescription?.toString().orEmpty().lowercase()
            (text.contains(query) || desc.contains(query)) && (node.isClickable || hasClickableParent(node))
        } ?: return false to "'$labelQuery' নামের কোনো ক্লিকযোগ্য বাটন স্ক্রিনে পাওয়া যায়নি।"

        val clickableTarget = if (target.isClickable) target else findClickableParent(target)
        val clicked = clickableTarget?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        val status = if (clicked) {
            "'$labelQuery' উপাদানে ক্লিক করা হয়েছে।"
        } else {
            "'$labelQuery' উপাদানটিতে ক্লিক করা যায়নি।"
        }
        _lastActionStatus.value = status
        return clicked to status
    }

    fun scrollScreen(scrollDown: Boolean): Pair<Boolean, String> {
        if (_isEmergencyStopped.value) {
            return false to "ইমার্জেন্সি স্টপ চালু আছে — স্ক্রল বন্ধ রাখা হয়েছে।"
        }
        val root = rootInActiveWindow
            ?: return false to "স্ক্রল করার জন্য সক্রিয় উইন্ডো পাওয়া যায়নি।"

        val scrollable = findMatchingNode(root) { it.isScrollable }
            ?: return false to "এই স্ক্রিনে স্ক্রলযোগ্য কোনো অংশ পাওয়া যায়নি।"

        val action = if (scrollDown) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        val ok = scrollable.performAction(action)
        val msg = if (ok) {
            if (scrollDown) "নিচে স্ক্রল করা হয়েছে।" else "উপরে স্ক্রল করা হয়েছে।"
        } else {
            "আর স্ক্রল করা যাচ্ছে না।"
        }
        _lastActionStatus.value = msg
        return ok to msg
    }

    fun enterTextIntoNode(targetLabel: String, textToEnter: String): Pair<Boolean, String> {
        if (_isEmergencyStopped.value) {
            return false to "ইমার্জেন্সি স্টপ চালু আছে — টেক্সট লেখা বন্ধ আছে।"
        }
        if (textToEnter.isBlank()) {
            return false to "লিখে দেওয়ার জন্য টেক্সট খালি।"
        }
        val root = rootInActiveWindow
            ?: return false to "বর্তমান স্ক্রিনের ইনপুট ফিল্ড পড়া যাচ্ছে না।"

        val query = targetLabel.trim().lowercase()
        val focusedInput = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val targetNode = when {
            query.isNotEmpty() -> findMatchingNode(root) { node ->
                node.isEditable && (
                    node.text?.toString().orEmpty().lowercase().contains(query) ||
                        node.hintText?.toString().orEmpty().lowercase().contains(query) ||
                        node.contentDescription?.toString().orEmpty().lowercase().contains(query)
                    )
            } ?: focusedInput?.takeIf { it.isEditable }
            focusedInput?.isEditable == true -> focusedInput
            else -> findMatchingNode(root) { it.isEditable }
        } ?: return false to "স্ক্রিনে কোনো লেখা যায় এমন ইনপুট বক্স পাওয়া যায়নি।"

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToEnter)
        }
        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val ok = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        val msg = if (ok) {
            "ইনপুট বক্সে '$textToEnter' লেখা হয়েছে।"
        } else {
            "ইনপুট বক্সে টেক্সট বসানো যায়নি।"
        }
        _lastActionStatus.value = msg
        return ok to msg
    }

    fun performBackAction(): Boolean {
        if (_isEmergencyStopped.value) return false
        return performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        output: MutableList<AccessibleUiNodeInfo>,
        maxNodes: Int
    ) {
        if (node == null || output.size >= maxNodes) return
        val label = sequenceOf(
            node.text?.toString(),
            node.contentDescription?.toString(),
            node.hintText?.toString()
        ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()

        if (label.isNotEmpty() && (node.isClickable || node.isEditable || node.isScrollable)) {
            output.add(
                AccessibleUiNodeInfo(
                    label = label.take(64),
                    viewId = node.viewIdResourceName.orEmpty(),
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    className = node.className?.toString()?.substringAfterLast('.').orEmpty()
                )
            )
        }

        for (i in 0 until node.childCount) {
            if (output.size >= maxNodes) break
            collectNodes(node.getChild(i), output, maxNodes)
        }
    }

    private fun findMatchingNode(
        node: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) {
            val found = findMatchingNode(node.getChild(i), predicate)
            if (found != null) return found
        }
        return null
    }

    private fun hasClickableParent(node: AccessibilityNodeInfo): Boolean =
        findClickableParent(node) != null

    private fun findClickableParent(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var current = node?.parent
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    companion object {
        @Volatile
        var instance: AriyaAccessibilityService? = null
            private set

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _isEmergencyStopped = MutableStateFlow(false)
        val isEmergencyStopped: StateFlow<Boolean> = _isEmergencyStopped.asStateFlow()

        private val _inspectedNodes = MutableStateFlow<List<AccessibleUiNodeInfo>>(emptyList())
        val inspectedNodes: StateFlow<List<AccessibleUiNodeInfo>> = _inspectedNodes.asStateFlow()

        private val _lastActionStatus = MutableStateFlow("")
        val lastActionStatus: StateFlow<String> = _lastActionStatus.asStateFlow()

        fun triggerEmergencyStop() {
            _isEmergencyStopped.value = true
            _lastActionStatus.value = "ইমার্জেন্সি স্টপ সক্রিয়: সব অ্যাসিস্টিভ অ্যাকশন তাৎক্ষণিক বন্ধ করা হয়েছে।"
        }

        fun clearEmergencyStop() {
            _isEmergencyStopped.value = false
            _lastActionStatus.value = "ইমার্জেন্সি স্টপ রিসেট করা হয়েছে।"
        }
    }
}
