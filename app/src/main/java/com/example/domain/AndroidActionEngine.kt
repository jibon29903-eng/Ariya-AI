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
import com.example.model.ContactCandidate
import com.example.model.InstalledAppEntry
import java.net.URLEncoder

/**
 * Safe Android Action Engine executing user-approved Basic Mode intents:
 * - Installed app discovery & launching
 * - System settings intents
 * - Authorized contact search, dialer opening, and confirmed call initiation
 * - WhatsApp interface launch & prepared message handoff
 */
class AndroidActionEngine(private val context: Context) {

    private val appAliases: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf("whatsapp", "হোয়াটসঅ্যাপ", "ওয়াটসঅ্যাপ", "واتساب"),
        "youtube" to listOf("youtube", "ইউটিউব", "يوتيوب"),
        "camera" to listOf("camera", "ক্যামেরা", "ক্যাম", "كاميرا"),
        "gallery" to listOf("gallery", "photos", "গ্যালারি", "ফটো", "ছবি", "المعرض"),
        "chrome" to listOf("chrome", "browser", "ক্রোম", "ব্রাউজার"),
        "maps" to listOf("maps", "গুগল ম্যাপ", "ম্যাপ", "خرائط"),
        "gmail" to listOf("gmail", "mail", "জিমেইল", "ইমেইল"),
        "phone" to listOf("phone", "dialer", "ফোন", "ডায়ালার"),
        "contacts" to listOf("contacts", "কন্টাক্টস", "কন্টাক্ট", "নম্বর"),
        "messages" to listOf("messages", "sms", "মেসেজ", "এসএমএস"),
        "settings" to listOf("settings", "সেটিংস", "الإعدادات")
    )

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

    fun openAppByQuery(rawQuery: String): Pair<Boolean, String> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return false to "কোন অ্যাপ খুলতে চান তা বলুন।"

        // Specialized OS shortcuts first
        if (appAliases["camera"]!!.any { it in q }) {
            return openCameraIntent()
        }
        if (appAliases["gallery"]!!.any { it in q }) {
            return openGalleryIntent()
        }
        if (appAliases["contacts"]!!.any { it in q }) {
            return openContactsApp()
        }
        if (appAliases["phone"]!!.any { it in q }) {
            return openDialer("")
        }
        if (appAliases["settings"]!!.any { it in q }) {
            return openSystemSettings("main")
        }

        // Package-based direct launches for WhatsApp / YouTube
        if (appAliases["whatsapp"]!!.any { it in q }) {
            val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { isPackageInstalled(it) }
            if (waPkg != null && launchPackage(waPkg)) {
                return true to "হোয়াটসঅ্যাপ চালু করা হয়েছে।"
            }
        }
        if (appAliases["youtube"]!!.any { it in q }) {
            if (isPackageInstalled("com.google.android.youtube") && launchPackage("com.google.android.youtube")) {
                return true to "ইউটিউব চালু করা হয়েছে।"
            }
        }

        // Fuzzy match across installed launcher apps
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
            true to "${matched.label} চালু করা হয়েছে।"
        } else {
            false to "'$rawQuery' অ্যাপটি এই ফোনে ইনস্টল করা নেই বা খুঁজে পাওয়া যায়নি।"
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

    fun openCameraIntent(): Pair<Boolean, String> {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to "ক্যামেরা খোলা হয়েছে।"
        }.getOrElse {
            false to "ডিভাইসের ক্যামেরা অ্যাপ খোলা যায়নি।"
        }
    }

    fun openGalleryIntent(): Pair<Boolean, String> {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to "গ্যালারি খোলা হয়েছে।"
        }.getOrElse {
            false to "গ্যালারি অ্যাপ খোলা যায়নি।"
        }
    }

    fun openContactsApp(): Pair<Boolean, String> {
        val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to "কন্টাক্টস খোলা হয়েছে।"
        }.getOrElse {
            false to "কন্টাক্টস অ্যাপ খোলা যায়নি।"
        }
    }

    fun openSystemSettings(query: String): Pair<Boolean, String> {
        val q = query.trim().lowercase()
        val (action, labelBn) = when {
            "wifi" in q || "ওয়াইফাই" in q || "wi-fi" in q ->
                Settings.ACTION_WIFI_SETTINGS to "ওয়াই-ফাই সেটিংস"
            "bluetooth" in q || "ব্লুটুথ" in q ->
                Settings.ACTION_BLUETOOTH_SETTINGS to "ব্লুটুথ সেটিংস"
            "display" in q || "ডিসপ্লে" in q || "brightness" in q ->
                Settings.ACTION_DISPLAY_SETTINGS to "ডিসপ্লে সেটিংস"
            "sound" in q || "সাউন্ড" in q || "volume" in q ->
                Settings.ACTION_SOUND_SETTINGS to "সাউন্ড সেটিংস"
            "location" in q || "লোকেশন" in q ->
                Settings.ACTION_LOCATION_SOURCE_SETTINGS to "লোকেশন সেটিংস"
            "battery" in q || "ব্যাটারি" in q ->
                Settings.ACTION_BATTERY_SAVER_SETTINGS to "ব্যাটারি সেটিংস"
            "accessibility" in q || "অ্যাক্সেসিবিলিটি" in q ->
                Settings.ACTION_ACCESSIBILITY_SETTINGS to "অ্যাক্সেসিবিলিটি সেটিংস"
            "notification" in q || "নোটিফিকেশন" in q ->
                Settings.ACTION_APP_NOTIFICATION_SETTINGS to "নোটিফিকেশন সেটিংস"
            else -> Settings.ACTION_SETTINGS to "সিস্টেম সেটিংস"
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to "$labelBn খোলা হয়েছে।"
        }.getOrElse {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(fallback)
                true to "মূল সিস্টেম সেটিংস খোলা হয়েছে।"
            }.getOrElse {
                false to "সিস্টেম সেটিংস খোলা যায়নি।"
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

    fun openDialer(phoneNumber: String): Pair<Boolean, String> {
        val uri = if (phoneNumber.isBlank()) Uri.parse("tel:") else Uri.parse("tel:${Uri.encode(phoneNumber)}")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to if (phoneNumber.isBlank()) "ডায়ালার খোলা হয়েছে।" else "$phoneNumber নম্বরের জন্য ডায়ালার খোলা হয়েছে।"
        }.getOrElse {
            false to "ফোন ডায়ালার খোলা যায়নি।"
        }
    }

    fun initiateConfirmedCall(phoneNumber: String): Pair<Boolean, String> {
        if (phoneNumber.isBlank()) return false to "সঠিক ফোন নম্বর পাওয়া যায়নি।"
        if (!hasCallPhonePermission()) {
            return openDialer(phoneNumber)
        }
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(phoneNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true to "$phoneNumber নম্বরে কল শুরু করা হয়েছে।"
        }.getOrElse {
            openDialer(phoneNumber)
        }
    }

    fun launchWhatsAppPreparedMessage(phoneNumber: String?, message: String): Pair<Boolean, String> {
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
                return true to "হোয়াটসঅ্যাপে মেসেজটি প্রস্তুত করে খোলা হয়েছে — পাঠানোর আগে দেখে নিন।"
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
            true to "হোয়াটসঅ্যাপে মেসেজ খসড়া পাঠানো হয়েছে — প্রাপক বেছে নিয়ে নিশ্চিত করে পাঠান।"
        }.getOrElse {
            false to "হোয়াটসঅ্যাপ খোলা যায়নি বা ইনস্টল করা নেই।"
        }
    }

    fun isPackageInstalled(packageName: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    }.getOrDefault(false)
}
