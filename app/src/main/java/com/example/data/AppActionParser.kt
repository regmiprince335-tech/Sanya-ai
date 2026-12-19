package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.model.ActionIconType
import com.example.model.PendingAppAction
import java.net.URLEncoder
import java.util.Locale

data class ParsedActionResult(
    val reply: String,
    val action: PendingAppAction?,
)

object AppActionParser {

    private val KNOWN_PACKAGES: Map<String, List<String>> = mapOf(
        "spotify" to listOf("com.spotify.music"),
        "youtube" to listOf("com.google.android.youtube"),
        "youtube music" to listOf("com.google.android.apps.youtube.music"),
        "instagram" to listOf("com.instagram.android"),
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "facebook" to listOf("com.facebook.katana", "com.facebook.lite"),
        "messenger" to listOf("com.facebook.orca"),
        "telegram" to listOf("org.telegram.messenger"),
        "snapchat" to listOf("com.snapchat.android"),
        "tiktok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "twitter" to listOf("com.twitter.android"),
        "x" to listOf("com.twitter.android"),
        "discord" to listOf("com.discord"),
        "reddit" to listOf("com.reddit.frontpage"),
        "linkedin" to listOf("com.linkedin.android"),
        "netflix" to listOf("com.netflix.mediaclient"),
        "prime video" to listOf("com.amazon.avod.thirdpartyclient"),
        "gmail" to listOf("com.google.android.gm"),
        "mail" to listOf("com.google.android.gm"),
        "email" to listOf("com.google.android.gm"),
        "google maps" to listOf("com.google.android.apps.maps"),
        "maps" to listOf("com.google.android.apps.maps"),
        "chrome" to listOf("com.android.chrome"),
        "browser" to listOf("com.android.chrome"),
        "drive" to listOf("com.google.android.apps.docs"),
        "google drive" to listOf("com.google.android.apps.docs"),
        "docs" to listOf("com.google.android.apps.docs.editors.docs"),
        "sheets" to listOf("com.google.android.apps.docs.editors.sheets"),
        "calendar" to listOf("com.google.android.calendar"),
        "notes" to listOf("com.google.android.keep", "com.samsung.android.app.notes"),
        "keep" to listOf("com.google.android.keep"),
        "photos" to listOf("com.google.android.apps.photos"),
        "gallery" to listOf("com.google.android.apps.photos", "com.sec.android.gallery3d"),
        "calculator" to listOf("com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator"),
        "clock" to listOf("com.google.android.deskclock", "com.sec.android.app.clockpackage"),
        "alarm" to listOf("com.google.android.deskclock", "com.sec.android.app.clockpackage"),
        "contacts" to listOf("com.google.android.contacts", "com.android.contacts"),
        "phone" to listOf("com.google.android.dialer", "com.android.dialer"),
        "dialer" to listOf("com.google.android.dialer", "com.android.dialer"),
        "messages" to listOf("com.google.android.apps.messaging", "com.android.mms"),
        "sms" to listOf("com.google.android.apps.messaging", "com.android.mms"),
        "play store" to listOf("com.android.vending"),
        "uber" to listOf("com.ubercab"),
        "zoom" to listOf("us.zoom.videomeetings"),
        "slack" to listOf("com.Slack"),
        "notion" to listOf("notion.id"),
    )

    private val KNOWN_WEB_FALLBACKS: Map<String, String> = mapOf(
        "spotify" to "https://open.spotify.com",
        "youtube" to "https://www.youtube.com",
        "instagram" to "https://www.instagram.com",
        "whatsapp" to "https://web.whatsapp.com",
        "gmail" to "https://mail.google.com",
        "google maps" to "https://maps.google.com",
        "maps" to "https://maps.google.com",
        "netflix" to "https://www.netflix.com",
        "reddit" to "https://www.reddit.com",
        "twitter" to "https://x.com",
        "x" to "https://x.com",
        "discord" to "https://discord.com/app",
        "github" to "https://github.com",
        "wikipedia" to "https://www.wikipedia.org",
    )

    private val OPEN_APP_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:can\s+you\s+|could\s+you\s+|please\s+)?(?:open|launch|start|run)\s+(?:the\s+)?(?:app\s+)?(.+?)(?:\s+app)?[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    private val TEXT_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?(?:text|sms|message)\s+(?:(.+?)\s+)?(?:saying|that\s+says|to\s+say)\s+(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val CALL_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?(?:call|dial)\s+([\d\s()+\-]{5,})[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    private val EMAIL_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?(?:email|mail)\s+(\S+@\S+?)(?:\s+(?:saying|that\s+says|that|with\s+message)\s+(.+))?[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    private val SEARCH_YOUTUBE_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?search\s+(?:on\s+)?youtube\s+(?:for\s+)?(.+?)[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    private val SEARCH_GOOGLE_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?(?:search|google)\s+(?:google\s+)?(?:for\s+)?(.+?)[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    private val NAVIGATE_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?(?:navigate\s+to|directions\s+to|show\s+map\s+of|open\s+maps\s+for)\s+(.+?)[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    private val WEBSITE_REGEX = Regex(
        """^(?:hey\s+sanya[,.\s]+|sanya[,.\s]+)?(?:please\s+)?(?:open|go\s+to|visit)\s+(?:website\s+)?((?:https?://)?[a-zA-Z0-9\-]+(?:\.[a-zA-Z]{2,})(?:/\S*)?)[.!?]*$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(context: Context, rawInput: String): ParsedActionResult? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null

        // 1. Text / SMS command
        TEXT_REGEX.matchEntire(text)?.let { match ->
            val recipientHint = match.groupValues[1].trim()
            val body = match.groupValues[2].trim()
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:")
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val reply = if (recipientHint.isNotBlank()) {
                "Got your message drafted for $recipientHint! Tap below to open Messages and pick their contact to send it."
            } else {
                "Here's your message ready to go — tap below to open Messages and choose who receives it."
            }
            return ParsedActionResult(
                reply = reply,
                action = PendingAppAction(
                    label = "Open Messages",
                    subtitle = body.take(48),
                    intent = intent,
                    iconType = ActionIconType.MESSAGE,
                ),
            )
        }

        // 2. Call / Dial command
        CALL_REGEX.matchEntire(text)?.let { match ->
            val displayNumber = match.groupValues[1].trim()
            val cleanNumber = displayNumber.replace(Regex("[^\\d+]"), "")
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ParsedActionResult(
                reply = "All set! Tap below to open your dialer with $displayNumber pre-filled — I'll let you hit call.",
                action = PendingAppAction(
                    label = "Call $displayNumber",
                    subtitle = "Opens Phone dialer",
                    intent = intent,
                    iconType = ActionIconType.CALL,
                ),
            )
        }

        // 3. Email command
        EMAIL_REGEX.matchEntire(text)?.let { match ->
            val address = match.groupValues[1].trim().trimEnd('.', ',', '!', '?')
            val body = match.groupValues[2].trim()
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:${Uri.encode(address)}")
                if (body.isNotEmpty()) {
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ParsedActionResult(
                reply = "Your email to $address is drafted and ready! Tap below to review and send it in your mail app.",
                action = PendingAppAction(
                    label = "Open Mail to $address",
                    subtitle = if (body.isNotEmpty()) body.take(48) else "Draft email",
                    intent = intent,
                    iconType = ActionIconType.EMAIL,
                ),
            )
        }

        // 4. YouTube search
        SEARCH_YOUTUBE_REGEX.matchEntire(text)?.let { match ->
            val query = match.groupValues[1].trim()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$encoded"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ParsedActionResult(
                reply = "Ready to look up \"$query\" on YouTube — tap below when you want to jump in!",
                action = PendingAppAction(
                    label = "Search YouTube",
                    subtitle = query,
                    intent = intent,
                    iconType = ActionIconType.SEARCH,
                ),
            )
        }

        // 5. Google / Web search
        SEARCH_GOOGLE_REGEX.matchEntire(text)?.let { match ->
            val query = match.groupValues[1].trim()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=$encoded"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ParsedActionResult(
                reply = "I queued up that search for \"$query\". Tap below to open it in your browser.",
                action = PendingAppAction(
                    label = "Search Google",
                    subtitle = query,
                    intent = intent,
                    iconType = ActionIconType.SEARCH,
                ),
            )
        }

        // 6. Maps / Directions
        NAVIGATE_REGEX.matchEntire(text)?.let { match ->
            val place = match.groupValues[1].trim()
            val encoded = URLEncoder.encode(place, "UTF-8")
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("geo:0,0?q=$encoded"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val webFallback = PendingAppAction(
                label = "Open in Browser",
                intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded"),
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
                iconType = ActionIconType.MAP,
            )
            return ParsedActionResult(
                reply = "Got the route to $place ready! Tap below to open Maps.",
                action = PendingAppAction(
                    label = "Open Maps",
                    subtitle = place,
                    intent = intent,
                    iconType = ActionIconType.MAP,
                    secondaryAction = webFallback,
                ),
            )
        }

        // 7. Direct website URL
        WEBSITE_REGEX.matchEntire(text)?.let { match ->
            val rawUrl = match.groupValues[1].trim()
            val fullUrl = if (rawUrl.startsWith("http://", ignoreCase = true) ||
                rawUrl.startsWith("https://", ignoreCase = true)
            ) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ParsedActionResult(
                reply = "Tap below to open $rawUrl in your browser!",
                action = PendingAppAction(
                    label = "Open $rawUrl",
                    subtitle = "Launch website",
                    intent = intent,
                    iconType = ActionIconType.SEARCH,
                ),
            )
        }

        // 8. Open ANY app dynamically via PackageManager + smart fallbacks
        OPEN_APP_REGEX.matchEntire(text)?.let { match ->
            val appNameRaw = match.groupValues[1].trim()
            // Avoid swallowing long conversational sentences like "open my heart to you"
            if (appNameRaw.split(Regex("\\s+")).size > 4) return null
            if (appNameRaw.lowercase(Locale.ROOT) in setOf("up", "your", "my", "this", "that", "it", "the door")) {
                return null
            }
            return resolveOpenAppAction(context, appNameRaw)
        }

        return null
    }

    private fun resolveOpenAppAction(context: Context, requestedName: String): ParsedActionResult {
        val pm = context.packageManager
        val normalized = requestedName.trim().lowercase(Locale.ROOT)

        // Special system intents first
        when (normalized) {
            "settings", "device settings", "system settings" -> {
                val intent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return ParsedActionResult(
                    reply = "Ready when you are — tap below to open Settings.",
                    action = PendingAppAction(
                        label = "Open Settings",
                        subtitle = "System preferences",
                        intent = intent,
                        iconType = ActionIconType.SETTINGS,
                    ),
                )
            }
            "wifi", "wi-fi", "wifi settings" -> {
                val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return ParsedActionResult(
                    reply = "Tap below to jump straight into Wi-Fi Settings.",
                    action = PendingAppAction(
                        label = "Open Wi-Fi Settings",
                        intent = intent,
                        iconType = ActionIconType.SETTINGS,
                    ),
                )
            }
            "bluetooth", "bluetooth settings" -> {
                val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return ParsedActionResult(
                    reply = "Tap below to open Bluetooth Settings.",
                    action = PendingAppAction(
                        label = "Open Bluetooth Settings",
                        intent = intent,
                        iconType = ActionIconType.SETTINGS,
                    ),
                )
            }
            "camera" -> {
                val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return ParsedActionResult(
                    reply = "Strike a pose! Tap below to open your Camera.",
                    action = PendingAppAction(
                        label = "Open Camera",
                        subtitle = "Ready to capture",
                        intent = intent,
                        iconType = ActionIconType.CAMERA,
                    ),
                )
            }
            "alarm", "alarms", "timer" -> {
                val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return ParsedActionResult(
                    reply = "Here you go — tap below to check your alarms.",
                    action = PendingAppAction(
                        label = "Open Alarms",
                        intent = intent,
                        iconType = ActionIconType.APP,
                    ),
                )
            }
            "calendar" -> {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return ParsedActionResult(
                    reply = "Tap below to open your Calendar.",
                    action = PendingAppAction(
                        label = "Open Calendar",
                        intent = intent,
                        iconType = ActionIconType.APP,
                    ),
                )
            }
        }

        // Dynamic search across ALL installed launcher apps on the device
        val launcherMatch = findInstalledLauncherApp(pm, normalized)
        if (launcherMatch != null) {
            val (label, launchIntent) = launcherMatch
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return ParsedActionResult(
                reply = "Found $label right on your phone! Tap below to open it.",
                action = PendingAppAction(
                    label = "Open $label",
                    subtitle = "Launch installed app",
                    intent = launchIntent,
                    iconType = ActionIconType.APP,
                ),
            )
        }

        // Known package name lookup fallback
        KNOWN_PACKAGES[normalized]?.forEach { pkg ->
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val displayLabel = requestedName.replaceFirstChar { it.titlecase(Locale.ROOT) }
                return ParsedActionResult(
                    reply = "Found $displayLabel! Tap below to launch it.",
                    action = PendingAppAction(
                        label = "Open $displayLabel",
                        subtitle = "Launch installed app",
                        intent = launchIntent,
                        iconType = ActionIconType.APP,
                    ),
                )
            }
        }

        // Offer Play Store search + Web fallback if app isn't installed locally
        val displayTitle = requestedName.replaceFirstChar { it.titlecase(Locale.ROOT) }
        val encoded = URLEncoder.encode(requestedName, "UTF-8")
        val playStoreIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://search?q=$encoded&c=apps"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val webUrl = KNOWN_WEB_FALLBACKS[normalized]
        val webFallback = webUrl?.let {
            PendingAppAction(
                label = "Open on Web",
                subtitle = it.removePrefix("https://"),
                intent = Intent(Intent.ACTION_VIEW, Uri.parse(it)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                iconType = ActionIconType.SEARCH,
            )
        }

        val replyText = if (webFallback != null) {
            "I couldn't spot $displayTitle installed on this device, so I've queued up Play Store and the web version below!"
        } else {
            "I couldn't find $displayTitle installed on this phone yet — want to check the Play Store for it?"
        }

        return ParsedActionResult(
            reply = replyText,
            action = PendingAppAction(
                label = "Find $displayTitle on Play Store",
                subtitle = "Not installed locally",
                intent = playStoreIntent,
                iconType = ActionIconType.PLAY_STORE,
                secondaryAction = webFallback,
            ),
        )
    }

    private fun findInstalledLauncherApp(
        pm: PackageManager,
        normalizedQuery: String,
    ): Pair<String, Intent>? {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            pm.queryIntentActivities(mainIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }

        var prefixMatch: Pair<String, Intent>? = null
        var containsMatch: Pair<String, Intent>? = null

        for (info in resolveInfos) {
            val label = info.loadLabel(pm).toString().trim()
            val labelLower = label.lowercase(Locale.ROOT)
            val packageName = info.activityInfo.packageName
            if (packageName == "com.aistudio.sanyaai.vknmrz") continue

            val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: continue

            if (labelLower == normalizedQuery) {
                return label to launchIntent
            }
            if (prefixMatch == null && labelLower.startsWith(normalizedQuery)) {
                prefixMatch = label to launchIntent
            } else if (containsMatch == null && labelLower.contains(normalizedQuery)) {
                containsMatch = label to launchIntent
            }
        }
        return prefixMatch ?: containsMatch
    }

    fun getAvailableAppsPreview(context: Context, limit: Int = 12): List<String> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return try {
            pm.queryIntentActivities(mainIntent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo.packageName
                    if (pkg == context.packageName) null else info.loadLabel(pm).toString().trim()
                }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
                .take(limit)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
