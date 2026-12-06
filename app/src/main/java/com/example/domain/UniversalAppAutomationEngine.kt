package com.example.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.AppLanguage
import com.example.model.WorkflowStepState
import com.example.model.WorkflowStepStatus

enum class AppTargetId(
    val displayName: String,
    val packages: List<String>
) {
    FACEBOOK("Facebook", listOf("com.facebook.katana", "com.facebook.lite")),
    INSTAGRAM("Instagram", listOf("com.instagram.android")),
    WHATSAPP("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b")),
    YOUTUBE("YouTube", listOf("com.google.android.youtube")),
    SHARE_SHEET("Share Sheet", emptyList());

    companion object {
        fun fromLabel(label: String): AppTargetId =
            entries.firstOrNull { it.displayName.equals(label.trim(), ignoreCase = true) } ?: SHARE_SHEET
    }
}

data class AppAutomationPlan(
    val target: AppTargetId,
    val captionText: String,
    val mediaUri: Uri?,
    val mediaMimeType: String,
    val isAppInstalled: Boolean,
    val requiresUserConfirmation: Boolean = true,
    val steps: List<WorkflowStepState>
)

interface AppAutomationAdapter {
    val target: AppTargetId
    fun isAvailable(context: Context): Boolean
    fun buildPlan(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): AppAutomationPlan

    fun executeHandoff(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): Pair<Boolean, String>
}

class FacebookAdapter : AppAutomationAdapter {
    override val target = AppTargetId.FACEBOOK

    override fun isAvailable(context: Context): Boolean =
        target.packages.any { isPackageInstalled(context, it) }

    override fun buildPlan(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): AppAutomationPlan = defaultPlan(context, target, captionText, mediaUri, mimeType, isAvailable(context), language)

    override fun executeHandoff(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): Pair<Boolean, String> = shareToTargetPackages(
        context = context,
        target = target,
        captionText = captionText,
        mediaUri = mediaUri,
        mimeType = mimeType,
        language = language
    )
}

class InstagramAdapter : AppAutomationAdapter {
    override val target = AppTargetId.INSTAGRAM

    override fun isAvailable(context: Context): Boolean =
        target.packages.any { isPackageInstalled(context, it) }

    override fun buildPlan(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): AppAutomationPlan = defaultPlan(context, target, captionText, mediaUri, mimeType, isAvailable(context), language)

    override fun executeHandoff(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): Pair<Boolean, String> = shareToTargetPackages(
        context = context,
        target = target,
        captionText = captionText,
        mediaUri = mediaUri,
        mimeType = mimeType,
        language = language
    )
}

class WhatsAppAdapter : AppAutomationAdapter {
    override val target = AppTargetId.WHATSAPP

    override fun isAvailable(context: Context): Boolean =
        target.packages.any { isPackageInstalled(context, it) }

    override fun buildPlan(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): AppAutomationPlan = defaultPlan(context, target, captionText, mediaUri, mimeType, isAvailable(context), language)

    override fun executeHandoff(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): Pair<Boolean, String> = shareToTargetPackages(
        context = context,
        target = target,
        captionText = captionText,
        mediaUri = mediaUri,
        mimeType = mimeType,
        language = language
    )
}

class GenericShareAdapter(override val target: AppTargetId) : AppAutomationAdapter {
    override fun isAvailable(context: Context): Boolean =
        target.packages.isEmpty() || target.packages.any { isPackageInstalled(context, it) }

    override fun buildPlan(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): AppAutomationPlan = defaultPlan(context, target, captionText, mediaUri, mimeType, isAvailable(context), language)

    override fun executeHandoff(
        context: Context,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): Pair<Boolean, String> = shareToTargetPackages(
        context = context,
        target = target,
        captionText = captionText,
        mediaUri = mediaUri,
        mimeType = mimeType,
        language = language
    )
}

/**
 * Registry-driven Universal App Automation Engine (V4.0).
 * Coordinates media attachment, AI caption generation, clipboard copy,
 * and safe Android intent handoff with mandatory user confirmation before opening target apps.
 */
object UniversalAppAutomationEngine {
    private val adapters: Map<AppTargetId, AppAutomationAdapter> = listOf(
        FacebookAdapter(),
        InstagramAdapter(),
        WhatsAppAdapter(),
        GenericShareAdapter(AppTargetId.YOUTUBE),
        GenericShareAdapter(AppTargetId.SHARE_SHEET)
    ).associateBy { it.target }

    fun adapterFor(target: AppTargetId): AppAutomationAdapter =
        adapters[target] ?: GenericShareAdapter(target)

    fun createPlan(
        context: Context,
        target: AppTargetId,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): AppAutomationPlan = adapterFor(target).buildPlan(context, captionText, mediaUri, mimeType, language)

    fun handoffWithClipboardCopy(
        context: Context,
        target: AppTargetId,
        captionText: String,
        mediaUri: Uri?,
        mimeType: String,
        language: AppLanguage
    ): Pair<Boolean, String> {
        if (captionText.isNotBlank()) {
            runCatching {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("ARIYA Draft", captionText))
            }
        }
        return adapterFor(target).executeHandoff(context, captionText, mediaUri, mimeType, language)
    }
}

private fun isPackageInstalled(context: Context, packageName: String): Boolean = runCatching {
    context.packageManager.getPackageInfo(packageName, 0)
    true
}.getOrDefault(false)

private fun defaultPlan(
    context: Context,
    target: AppTargetId,
    captionText: String,
    mediaUri: Uri?,
    mimeType: String,
    installed: Boolean,
    language: AppLanguage
): AppAutomationPlan {
    val steps = when (language) {
        AppLanguage.BENGALI -> listOf(
            WorkflowStepState(
                1,
                "মিডিয়া / বিষয় প্রস্তুতি",
                if (mediaUri != null) "মিডিয়া সংযুক্ত" else "টেক্সট ইনপুট প্রস্তুত",
                WorkflowStepStatus.COMPLETED
            ),
            WorkflowStepState(
                2,
                "AI ক্যাপশন ও হ্যাশট্যাগ",
                if (captionText.isNotBlank()) "খসড়া প্রস্তুত" else "তৈরির অপেক্ষায়",
                if (captionText.isNotBlank()) WorkflowStepStatus.COMPLETED else WorkflowStepStatus.PENDING
            ),
            WorkflowStepState(
                3,
                "ক্লিপবোর্ডে কপি ও ${target.displayName} যাচাই",
                if (installed) "${target.displayName} প্রস্তুত" else "অ্যাপ নেই — শেয়ার শিট ব্যবহার হবে",
                WorkflowStepStatus.WAITING_FOR_USER
            ),
            WorkflowStepState(
                4,
                "চূড়ান্ত অনুমোদন ও হ্যান্ডঅফ",
                "পাবলিশ করার আগে আপনার অনুমোদন প্রয়োজন",
                WorkflowStepStatus.PENDING
            )
        )
        AppLanguage.ENGLISH -> listOf(
            WorkflowStepState(
                1,
                "Prepare Media / Topic",
                if (mediaUri != null) "Media attached" else "Topic ready",
                WorkflowStepStatus.COMPLETED
            ),
            WorkflowStepState(
                2,
                "AI Caption & Hashtags",
                if (captionText.isNotBlank()) "Draft ready" else "Waiting to generate",
                if (captionText.isNotBlank()) WorkflowStepStatus.COMPLETED else WorkflowStepStatus.PENDING
            ),
            WorkflowStepState(
                3,
                "Clipboard Copy & ${target.displayName} Check",
                if (installed) "${target.displayName} detected" else "App not found — Share Sheet fallback",
                WorkflowStepStatus.WAITING_FOR_USER
            ),
            WorkflowStepState(
                4,
                "Confirm & Open Target App",
                "Awaiting explicit user confirmation before handoff",
                WorkflowStepStatus.PENDING
            )
        )
        AppLanguage.ARABIC -> listOf(
            WorkflowStepState(
                1,
                "تجهيز الوسائط / الموضوع",
                if (mediaUri != null) "تم إرفاق الوسائط" else "الموضوع جاهز",
                WorkflowStepStatus.COMPLETED
            ),
            WorkflowStepState(
                2,
                "وصف ووسوم الذكاء الاصطناعي",
                if (captionText.isNotBlank()) "المسودة جاهزة" else "في انتظار الإنشاء",
                if (captionText.isNotBlank()) WorkflowStepStatus.COMPLETED else WorkflowStepStatus.PENDING
            ),
            WorkflowStepState(
                3,
                "النسخ والتحقق من ${target.displayName}",
                if (installed) "${target.displayName} مثبت" else "سيتم استخدام قائمة المشاركة",
                WorkflowStepStatus.WAITING_FOR_USER
            ),
            WorkflowStepState(
                4,
                "التأكيد والفتح",
                "يتطلب موافقتك الصريحة قبل المتابعة",
                WorkflowStepStatus.PENDING
            )
        )
    }
    return AppAutomationPlan(
        target = target,
        captionText = captionText,
        mediaUri = mediaUri,
        mediaMimeType = mimeType,
        isAppInstalled = installed,
        requiresUserConfirmation = true,
        steps = steps
    )
}

private fun shareToTargetPackages(
    context: Context,
    target: AppTargetId,
    captionText: String,
    mediaUri: Uri?,
    mimeType: String,
    language: AppLanguage
): Pair<Boolean, String> {
    val installedPkg = target.packages.firstOrNull { isPackageInstalled(context, it) }
    val resolvedMime = if (mediaUri != null) mimeType else "text/plain"

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = resolvedMime
        if (captionText.isNotBlank()) {
            putExtra(Intent.EXTRA_TEXT, captionText)
        }
        if (mediaUri != null) {
            putExtra(Intent.EXTRA_STREAM, mediaUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (installedPkg != null) {
            setPackage(installedPkg)
        }
    }

    val useTargetDirectly = installedPkg != null && sendIntent.resolveActivity(context.packageManager) != null
    val launchIntent = if (useTargetDirectly) {
        sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    } else {
        val fallback = Intent(sendIntent).apply { setPackage(null) }
        Intent.createChooser(fallback, "ARIYA ${target.displayName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    val launched = runCatching {
        context.startActivity(launchIntent)
        true
    }.getOrDefault(false)

    val message = if (launched) {
        when (language) {
            AppLanguage.BENGALI ->
                if (useTargetDirectly) {
                    "${target.displayName} খোলা হয়েছে ও ক্যাপশন কপি করা হয়েছে। অনুগ্রহ করে দেখে পোস্ট/শেয়ার চাপুন।"
                } else {
                    "${target.displayName} পাওয়া যায়নি; ক্যাপশন কপি করে সিস্টেম শেয়ার শিট খোলা হয়েছে।"
                }
            AppLanguage.ENGLISH ->
                if (useTargetDirectly) {
                    "Opened ${target.displayName} and copied caption to clipboard. Review and tap Post/Share to finish."
                } else {
                    "${target.displayName} was not found installed; copied caption and opened System Share Sheet."
                }
            AppLanguage.ARABIC ->
                if (useTargetDirectly) {
                    "تم فتح ${target.displayName} ونسخ الوصف إلى الحافظة. راجع ثم اضغط نشر."
                } else {
                    "التطبيق ${target.displayName} غير مثبت؛ تم نسخ النص وفتح قائمة المشاركة."
                }
        }
    } else {
        when (language) {
            AppLanguage.BENGALI -> "${target.displayName} বা শেয়ার শিট খোলা যায়নি।"
            AppLanguage.ENGLISH -> "Unable to open ${target.displayName} or System Share Sheet."
            AppLanguage.ARABIC -> "تعذر فتح ${target.displayName} أو قائمة المشاركة."
        }
    }
    return launched to message
}
