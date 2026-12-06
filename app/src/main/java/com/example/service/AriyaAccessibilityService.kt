package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.preferences.UserPreferencesRepository
import com.example.model.AccessibleUiNodeInfo
import com.example.model.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Optional assistive AccessibilityService for ARIYA AI Advanced Mode.
 * Strict safeguards:
 * - Only operates when user explicitly enables Accessibility in Android Settings AND enables it in ARIYA.
 * - Never performs secret background actions.
 * - Instant Emergency Stop disables all node actions immediately.
 */
class AriyaAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var currentLanguage: AppLanguage = AppLanguage.BENGALI

    private fun loc(bn: String, en: String, ar: String): String =
        locFor(currentLanguage, bn, en, ar)

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
        serviceScope.launch {
            UserPreferencesRepository(applicationContext).preferences.collect { prefs ->
                currentLanguage = prefs.language
                latestKnownLanguage = prefs.language
            }
        }
        _lastActionStatus.value = loc(
            "অ্যাসিস্টিভ সার্ভিস সংযুক্ত হয়েছে।",
            "Assistive service connected.",
            "تم توصيل خدمة إمكانية الوصول."
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Passive inspection only; never intercept passwords or trigger hidden actions.
        if (event == null || event.isPassword) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            _currentForegroundPackage.value = pkg
        }
    }

    override fun onInterrupt() {
        _lastActionStatus.value = loc(
            "অ্যাসিস্টিভ সার্ভিস বিরতিতে আছে।",
            "Assistive service paused.",
            "خدمة إمكانية الوصول متوقفة مؤقتاً."
        )
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isServiceConnected.value = false
        _currentForegroundPackage.value = ""
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        _isServiceConnected.value = false
        _currentForegroundPackage.value = ""
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun inspectVisibleNodes(): List<AccessibleUiNodeInfo> {
        if (_isEmergencyStopped.value) return emptyList()
        val root = rootInActiveWindow ?: return emptyList()
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isNotBlank() && pkg != packageName) {
            _currentForegroundPackage.value = pkg
        }
        val collected = mutableListOf<AccessibleUiNodeInfo>()
        collectNodes(root, collected, maxNodes = 60)
        _inspectedNodes.value = collected
        return collected
    }

    fun clickNodeByLabel(labelQuery: String): Pair<Boolean, String> {
        if (_isEmergencyStopped.value) {
            return false to loc(
                "ইমার্জেন্সি স্টপ চালু আছে — কোনো স্ক্রিন অ্যাকশন চালানো হয়নি।",
                "Emergency Stop is active — no screen action executed.",
                "الإيقاف الطارئ نشط — لم يتم تنفيذ أي إجراء."
            )
        }
        val query = labelQuery.trim().lowercase()
        if (query.isEmpty()) {
            return false to loc(
                "কোন বাটন বা উপাদানে ক্লিক করতে হবে তা নির্দিষ্ট করুন।",
                "Specify which button or element to click.",
                "حدد الزر أو العنصر المراد النقر عليه."
            )
        }

        val root = rootInActiveWindow
            ?: return false to loc(
                "বর্তমান স্ক্রিনের উপাদানগুলো পড়া যাচ্ছে না।",
                "Cannot read elements on the current screen.",
                "تعذر قراءة عناصر الشاشة الحالية."
            )

        val target = findMatchingNode(root) { node ->
            val text = node.text?.toString().orEmpty().lowercase()
            val desc = node.contentDescription?.toString().orEmpty().lowercase()
            (text.contains(query) || desc.contains(query)) && (node.isClickable || hasClickableParent(node))
        } ?: return false to loc(
            "'$labelQuery' নামের কোনো ক্লিকযোগ্য বাটন স্ক্রিনে পাওয়া যায়নি।",
            "No clickable button named '$labelQuery' found on screen.",
            "لم يتم العثور على زر قابل للنقر باسم '$labelQuery'."
        )

        val clickableTarget = if (target.isClickable) target else findClickableParent(target)
        val clicked = clickableTarget?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        val status = if (clicked) {
            loc(
                "'$labelQuery' উপাদানে ক্লিক করা হয়েছে।",
                "Clicked '$labelQuery'.",
                "تم النقر على '$labelQuery'."
            )
        } else {
            loc(
                "'$labelQuery' উপাদানটিতে ক্লিক করা যায়নি।",
                "Could not click '$labelQuery'.",
                "تعذر النقر على '$labelQuery'."
            )
        }
        _lastActionStatus.value = status
        return clicked to status
    }

    fun scrollScreen(scrollDown: Boolean): Pair<Boolean, String> {
        if (_isEmergencyStopped.value) {
            return false to loc(
                "ইমার্জেন্সি স্টপ চালু আছে — স্ক্রল বন্ধ রাখা হয়েছে।",
                "Emergency Stop is active — scrolling is disabled.",
                "الإيقاف الطارئ نشط — تم إيقاف التمرير."
            )
        }
        val root = rootInActiveWindow
            ?: return false to loc(
                "স্ক্রল করার জন্য সক্রিয় উইন্ডো পাওয়া যায়নি।",
                "No active window found to scroll.",
                "لم يتم العثور على نافذة نشطة للتمرير."
            )

        val scrollable = findMatchingNode(root) { it.isScrollable }
            ?: return false to loc(
                "এই স্ক্রিনে স্ক্রলযোগ্য কোনো অংশ পাওয়া যায়নি।",
                "No scrollable region found on this screen.",
                "لا توجد منطقة قابلة للتمرير على هذه الشاشة."
            )

        val action = if (scrollDown) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        val ok = scrollable.performAction(action)
        val msg = if (ok) {
            if (scrollDown) {
                loc("নিচে স্ক্রল করা হয়েছে।", "Scrolled down.", "تم التمرير للأسفل.")
            } else {
                loc("উপরে স্ক্রল করা হয়েছে।", "Scrolled up.", "تم التمرير للأعلى.")
            }
        } else {
            loc(
                "আর স্ক্রল করা যাচ্ছে না।",
                "Cannot scroll further.",
                "لا يمكن التمرير أكثر."
            )
        }
        _lastActionStatus.value = msg
        return ok to msg
    }

    fun enterTextIntoNode(targetLabel: String, textToEnter: String): Pair<Boolean, String> {
        if (_isEmergencyStopped.value) {
            return false to loc(
                "ইমার্জেন্সি স্টপ চালু আছে — টেক্সট লেখা বন্ধ আছে।",
                "Emergency Stop is active — text entry is paused.",
                "الإيقاف الطارئ نشط — تم إيقاف إدخال النص."
            )
        }
        if (textToEnter.isBlank()) {
            return false to loc(
                "লিখে দেওয়ার জন্য টেক্সট খালি।",
                "Text to enter is empty.",
                "النص المراد إدخاله فارغ."
            )
        }
        val root = rootInActiveWindow
            ?: return false to loc(
                "বর্তমান স্ক্রিনের ইনপুট ফিল্ড পড়া যাচ্ছে না।",
                "Cannot read input fields on the current screen.",
                "تعذر قراءة حقول الإدخال على الشاشة الحالية."
            )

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
        } ?: return false to loc(
            "স্ক্রিনে কোনো লেখা যায় এমন ইনপুট বক্স পাওয়া যায়নি।",
            "No editable input box found on screen.",
            "لم يتم العثور على حقل نصي قابل للكتابة."
        )

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToEnter)
        }
        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val ok = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        val msg = if (ok) {
            loc(
                "ইনপুট বক্সে '$textToEnter' লেখা হয়েছে।",
                "Entered '$textToEnter' into input box.",
                "تم إدخال '$textToEnter' في حقل النص."
            )
        } else {
            loc(
                "ইনপুট বক্সে টেক্সট বসানো যায়নি।",
                "Could not enter text into the input box.",
                "تعذر إدخال النص في الحقل."
            )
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

        @Volatile
        private var latestKnownLanguage: AppLanguage = AppLanguage.BENGALI

        private fun locFor(language: AppLanguage, bn: String, en: String, ar: String): String = when (language) {
            AppLanguage.BENGALI -> bn
            AppLanguage.ENGLISH -> en
            AppLanguage.ARABIC -> ar
        }

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _isEmergencyStopped = MutableStateFlow(false)
        val isEmergencyStopped: StateFlow<Boolean> = _isEmergencyStopped.asStateFlow()

        private val _inspectedNodes = MutableStateFlow<List<AccessibleUiNodeInfo>>(emptyList())
        val inspectedNodes: StateFlow<List<AccessibleUiNodeInfo>> = _inspectedNodes.asStateFlow()

        private val _currentForegroundPackage = MutableStateFlow("")
        val currentForegroundPackage: StateFlow<String> = _currentForegroundPackage.asStateFlow()

        private val _lastActionStatus = MutableStateFlow("")
        val lastActionStatus: StateFlow<String> = _lastActionStatus.asStateFlow()

        fun triggerEmergencyStop(language: AppLanguage = latestKnownLanguage) {
            _isEmergencyStopped.value = true
            _lastActionStatus.value = locFor(
                language,
                "ইমার্জেন্সি স্টপ সক্রিয়: সব অ্যাসিস্টিভ অ্যাকশন তাৎক্ষণিক বন্ধ করা হয়েছে।",
                "Emergency Stop active: all assistive actions halted immediately.",
                "الإيقاف الطارئ نشط: تم إيقاف جميع إجراءات المساعدة فوراً."
            )
        }

        fun clearEmergencyStop(language: AppLanguage = latestKnownLanguage) {
            _isEmergencyStopped.value = false
            _lastActionStatus.value = locFor(
                language,
                "ইমার্জেন্সি স্টপ রিসেট করা হয়েছে।",
                "Emergency Stop reset.",
                "تمت إعادة تعيين الإيقاف الطارئ."
            )
        }
    }
}
