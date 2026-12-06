package com.example.domain

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.model.AppLanguage
import com.example.model.ContactCandidate
import com.example.model.InstalledAppEntry
import java.net.URLEncoder

/**
 * Safe Android Action Engine executing user-approved Basic Mode intents with full BN/EN/AR messages:
 * - Installed app discovery & launching (including Facebook, Instagram, WhatsApp, YouTube)
 * - System settings intents
 * - Authorized contact search, dialer opening, and confirmed call initiation
 * - WhatsApp interface launch & prepared message handoff
 */
class AndroidActionEngine(private val context: Context) {

    private val appAliases: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("whatsapp", "হোয়াটসঅ্যাপ", "ওয়াটসঅ্যাপ", "واتساب"),
        "facebook" to listOf("facebook", "fb", "ফেসবুক", "فيسبوك"),
        "instagram" to listOf("instagram", "insta", "ইনস্টাগ্রাম", "إنستغرام", "انستقرام"),
        "youtube" to listOf("youtube", "ইউটিউব", "يوتيوب"),
        "camera" to listOf("camera", "ক্যামেরা", "ক্যাম", "كاميرا"),
        "gallery" to listOf("gallery", "photos", "গ্যালারি", "ফটো", "ছবি", "المعرض"),
        "chrome" to listOf("chrome", "browser", "ক্রোম", "ব্রাউজার", "متصفح"),
        "maps" to listOf("maps", "গুগল ম্যাপ", "ম্যাপ", "خرائط"),
        "gmail" to listOf("gmail", "mail", "জিমেইল", "ইমেইল", "بريد"),
        "phone" to listOf("phone", "dialer", "ফোন", "ডায়ালার", "هاتف"),
        "contacts" to listOf("contacts", "কন্টাক্টস", "কন্টাক্ট", "নম্বর", "جهات الاتصال"),
        "messages" to listOf("messages", "sms", "মেসেজ", "এসএমএস", "الرسائل"),
        "settings" to listOf("settings", "সেটিংস", "الإعدادات")
    )

    private fun loc(language: AppLanguage, bn: String, en: String, ar: String): String = when (language) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    fun listInstalledLauncherApps(): List<InstalledAppEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(mainIntent, 0)
        return resolved
            .map { info ->
                InstalledAppEntry(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun openAppByQuery(rawQuery: String, language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) {
            return false to loc(
                language,
                "কোন অ্যাপ খুলতে চান তা বলুন।",
                "Please specify which app to open.",
                "يرجى تحديد التطبيق الذي تريد فتحه."
            )
        }

        if (appAliases["camera"]!!.any { it in q }) return openCameraIntent(language)
        if (appAliases["gallery"]!!.any { it in q }) return openGalleryIntent(language)
        if (appAliases["contacts"]!!.any { it in q }) return openContactsApp(language)
        if (appAliases["phone"]!!.any { it in q }) return openDialer("", language)
        if (appAliases["settings"]!!.any { it in q }) return openSystemSettings("main", language)

        if (appAliases["whatsapp"]!!.any { it in q }) {
            val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { isPackageInstalled(it) }
            if (waPkg != null && launchPackage(waPkg)) {
                return true to loc(language, "হোয়াটসঅ্যাপ চালু করা হয়েছে।", "Opened WhatsApp.", "تم فتح واتساب.")
            }
        }
        if (appAliases["facebook"]!!.any { it in q }) {
            val fbPkg = listOf("com.facebook.katana", "com.facebook.lite").firstOrNull { isPackageInstalled(it) }
            if (fbPkg != null && launchPackage(fbPkg)) {
                return true to loc(language, "ফেসবুক চালু করা হয়েছে।", "Opened Facebook.", "تم فتح فيسبوك.")
            }
        }
        if (appAliases["instagram"]!!.any { it in q }) {
            if (isPackageInstalled("com.instagram.android") && launchPackage("com.instagram.android")) {
                return true to loc(language, "ইনস্টাগ্রাম চালু করা হয়েছে।", "Opened Instagram.", "تم فتح إنستغرام.")
            }
        }
        if (appAliases["youtube"]!!.any { it in q }) {
            if (isPackageInstalled("com.google.android.youtube") && launchPackage("com.google.android.youtube")) {
                return true to loc(language, "ইউটিউব চালু করা হয়েছে।", "Opened YouTube.", "تم فتح يوتيوب.")
            }
        }

        val apps = listInstalledLauncherApps()
        val canonicalKey = appAliases.entries.firstOrNull { (_, aliases) ->
            aliases.any { alias -> alias in q }
        }?.key

        val matched = apps.firstOrNull { entry ->
            val labelLower = entry.label.lowercase()
            val pkgLower = entry.packageName.lowercase()
            labelLower.contains(q) ||
                q.contains(labelLower) ||
                (canonicalKey != null && (labelLower.contains(canonicalKey) || pkgLower.contains(canonicalKey)))
        }

        return if (matched != null && launchPackage(matched.packageName)) {
            true to loc(
                language,
                "${matched.label} চালু করা হয়েছে।",
                "Opened ${matched.label}.",
                "تم فتح ${matched.label}."
            )
        } else {
            false to loc(
                language,
                "'$rawQuery' অ্যাপটি এই ফোনে ইনস্টল করা নেই বা খুঁজে পাওয়া যায়নি।",
                "'$rawQuery' does not appear to be installed on this device.",
                "التطبيق '$rawQuery' غير مثبت أو لم يتم العثور عليه."
            )
        }
    }

    fun launchPackage(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun openCameraIntent(language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to loc(language, "ক্যামেরা খোলা হয়েছে।", "Opened Camera.", "تم فتح الكاميرا.")
        }.getOrElse {
            false to loc(language, "ডিভাইসের ক্যামেরা অ্যাপ খোলা যায়নি।", "Could not open device Camera app.", "تعذر فتح تطبيق الكاميرا.")
        }
    }

    fun openGalleryIntent(language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to loc(language, "গ্যালারি খোলা হয়েছে।", "Opened Gallery.", "تم فتح المعرض.")
        }.getOrElse {
            false to loc(language, "গ্যালারি অ্যাপ খোলা যায়নি।", "Could not open Gallery app.", "تعذر فتح تطبيق المعرض.")
        }
    }

    fun openContactsApp(language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to loc(language, "কন্টাক্টস খোলা হয়েছে।", "Opened Contacts.", "تم فتح جهات الاتصال.")
        }.getOrElse {
            false to loc(language, "কন্টাক্টস অ্যাপ খোলা যায়নি।", "Could not open Contacts app.", "تعذر فتح جهات الاتصال.")
        }
    }

    fun openSystemSettings(query: String, language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        val q = query.trim().lowercase()
        val (action, label) = when {
            "wifi" in q || "ওয়াইফাই" in q || "wi-fi" in q || "واي فاي" in q ->
                Settings.ACTION_WIFI_SETTINGS to loc(language, "ওয়াই-ফাই সেটিংস", "Wi-Fi Settings", "إعدادات واي فاي")
            "bluetooth" in q || "ব্লুটুথ" in q || "بلوتوث" in q ->
                Settings.ACTION_BLUETOOTH_SETTINGS to loc(language, "ব্লুটুথ সেটিংস", "Bluetooth Settings", "إعدادات البلوتوث")
            "display" in q || "ডিসপ্লে" in q || "brightness" in q ->
                Settings.ACTION_DISPLAY_SETTINGS to loc(language, "ডিসপ্লে সেটিংস", "Display Settings", "إعدادات العرض")
            "sound" in q || "সাউন্ড" in q || "volume" in q ->
                Settings.ACTION_SOUND_SETTINGS to loc(language, "সাউন্ড সেটিংস", "Sound Settings", "إعدادات الصوت")
            "location" in q || "লোকেশন" in q ->
                Settings.ACTION_LOCATION_SOURCE_SETTINGS to loc(language, "লোকেশন সেটিংস", "Location Settings", "إعدادات الموقع")
            "battery" in q || "ব্যাটারি" in q ->
                Settings.ACTION_BATTERY_SAVER_SETTINGS to loc(language, "ব্যাটারি সেটিংস", "Battery Settings", "إعدادات البطارية")
            "accessibility" in q || "অ্যাক্সেসিবিলিটি" in q ->
                Settings.ACTION_ACCESSIBILITY_SETTINGS to loc(language, "অ্যাক্সেসিবিলিটি সেটিংস", "Accessibility Settings", "إعدادات إمكانية الوصول")
            "notification" in q || "নোটিফিকেশন" in q ->
                Settings.ACTION_APP_NOTIFICATION_SETTINGS to loc(language, "নোটিফিকেশন সেটিংস", "Notification Settings", "إعدادات الإشعارات")
            else -> Settings.ACTION_SETTINGS to loc(language, "সিস্টেম সেটিংস", "System Settings", "إعدادات النظام")
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to loc(language, "$label খোলা হয়েছে।", "Opened $label.", "تم فتح $label.")
        }.getOrElse {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(fallback)
                true to loc(language, "মূল সিস্টেম সেটিংস খোলা হয়েছে।", "Opened System Settings.", "تم فتح إعدادات النظام.")
            }.getOrElse {
                false to loc(language, "সিস্টেম সেটিংস খোলা যায়নি।", "Could not open System Settings.", "تعذر فتح إعدادات النظام.")
            }
        }
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasCallPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    fun searchContactsByName(nameQuery: String): List<ContactCandidate> {
        if (!hasContactsPermission() || nameQuery.isBlank()) return emptyList()
        val queryLower = nameQuery.trim().lowercase()
        val results = mutableListOf<ContactCandidate>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < 10) {
                    val name = cursor.getString(nameIdx).orEmpty()
                    val num = cursor.getString(numIdx).orEmpty().trim()
                    if (name.lowercase().contains(queryLower) && num.isNotBlank()) {
                        if (results.none { it.phoneNumber == num }) {
                            results.add(ContactCandidate(name = name, phoneNumber = num))
                        }
                    }
                }
            }
        }
        return results
    }

    fun readPickedContact(contactUri: Uri): ContactCandidate? {
        if (!hasContactsPermission()) return null
        var displayName = ""
        var contactId = ""
        runCatching {
            context.contentResolver.query(contactUri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                    val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                    val hasPhoneIdx = cursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)
                    if (idIdx >= 0) contactId = cursor.getString(idIdx).orEmpty()
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx).orEmpty()
                    val hasPhone = if (hasPhoneIdx >= 0) cursor.getInt(hasPhoneIdx) > 0 else false
                    if (hasPhone && contactId.isNotEmpty()) {
                        context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                            arrayOf(contactId),
                            null
                        )?.use { phoneCursor ->
                            if (phoneCursor.moveToFirst()) {
                                val num = phoneCursor.getString(0).orEmpty().trim()
                                if (num.isNotBlank()) {
                                    return ContactCandidate(displayName.ifEmpty { "Contact" }, num)
                                }
                            }
                        }
                    }
                }
            }
        }
        return null
    }

    fun openDialer(phoneNumber: String, language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        val uri = if (phoneNumber.isBlank()) Uri.parse("tel:") else Uri.parse("tel:${Uri.encode(phoneNumber)}")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to if (phoneNumber.isBlank()) {
                loc(language, "ডায়ালার খোলা হয়েছে।", "Opened Phone Dialer.", "تم فتح لوحة الاتصال.")
            } else {
                loc(language, "$phoneNumber নম্বরের জন্য ডায়ালার খোলা হয়েছে।", "Opened dialer for $phoneNumber.", "تم فتح لوحة الاتصال للرقم $phoneNumber.")
            }
        }.getOrElse {
            false to loc(language, "ফোন ডায়ালার খোলা যায়নি।", "Could not open Phone Dialer.", "تعذر فتح لوحة الاتصال.")
        }
    }

    fun initiateConfirmedCall(phoneNumber: String, language: AppLanguage = AppLanguage.BENGALI): Pair<Boolean, String> {
        if (phoneNumber.isBlank()) {
            return false to loc(language, "সঠিক ফোন নম্বর পাওয়া যায়নি।", "No valid phone number provided.", "لم يتم العثور على رقم هاتف صالح.")
        }
        if (!hasCallPhonePermission()) {
            return openDialer(phoneNumber, language)
        }
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to loc(language, "$phoneNumber নম্বরে কল শুরু করা হয়েছে।", "Calling $phoneNumber.", "جارٍ الاتصال بالرقم $phoneNumber.")
        }.getOrElse {
            openDialer(phoneNumber, language)
        }
    }

    fun launchWhatsAppPreparedMessage(
        phoneNumber: String?,
        message: String,
        language: AppLanguage = AppLanguage.BENGALI
    ): Pair<Boolean, String> {
        val cleanedNumber = phoneNumber.orEmpty().replace(Regex("[^0-9+]"), "")
        val encodedMsg = URLEncoder.encode(message, "UTF-8")

        if (cleanedNumber.isNotBlank()) {
            val digitsOnly = cleanedNumber.removePrefix("+")
            val waUrl = "https://wa.me/$digitsOnly?text=$encodedMsg"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) {
                return true to loc(
                    language,
                    "হোয়াটসঅ্যাপে মেসেজটি প্রস্তুত করে খোলা হয়েছে — পাঠানোর আগে দেখে নিন।",
                    "Prepared message in WhatsApp — review and tap Send.",
                    "تم تجهيز الرسالة في واتساب — راجعها ثم اضغط إرسال."
                )
            }
        }

        val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { isPackageInstalled(it) }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            if (waPkg != null) setPackage(waPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(sendIntent)
            true to loc(
                language,
                "হোয়াটসঅ্যাপে মেসেজ খসড়া পাঠানো হয়েছে — প্রাপক বেছে নিয়ে নিশ্চিত করে পাঠান।",
                "Opened WhatsApp with prepared draft — pick recipient and send.",
                "تم فتح واتساب بالمسودة — اختر المستلم وأرسلها."
            )
        }.getOrElse {
            false to loc(
                language,
                "হোয়াটসঅ্যাপ খোলা যায়নি বা ইনস্টল করা নেই।",
                "WhatsApp is not installed or could not be opened.",
                "تعذر فتح واتساب أو أنه غير مثبت."
            )
        }
    }

    fun isPackageInstalled(packageName: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)
}
