package com.diamantes_lab.dyna_notch

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One GitHub release that is newer than the installed app. */
internal data class UpdateInfo(
    val tag: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val pageUrl: String,
    val assetName: String?,
    val assetUrl: String?,
    val assetSize: Long
)

/**
 * In-app updates for the GitHub-release build.
 *
 * Step 1: ask GitHub for the latest release every chosen interval (30 min to 24 h), show an "Update available" screen.
 * Step 2: download the APK straight into a PackageInstaller session and let Android confirm it.
 *
 * Only public APIs: HttpURLConnection, org.json, PackageInstaller.
 * Needs INTERNET and REQUEST_INSTALL_PACKAGES in the manifest. The new APK must be signed with
 * the same key as the installed one, otherwise Android refuses the update.
 */
internal object UpdateManager {
    const val OWNER = "DiamantesStudios"
    const val REPO = "Dyna-Notch"

    private const val KEY_ENABLED = "update_check_enabled"
    private const val KEY_LAST_CHECK = "update_last_check"
    private const val KEY_SNOOZE_UNTIL = "update_snooze_until"
    private const val KEY_ANNOUNCED_TAG = "update_announced_tag"
    private const val KEY_ANNOUNCED_AT = "update_announced_at"
    private const val REANNOUNCE_MS = 12L * 60L * 60L * 1000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val KEY_INTERVAL_MIN = "update_check_interval_min"
    private const val KEY_CARD_STYLE = "update_card_style"

    const val STYLE_CLASSIC = 0
    const val STYLE_COMPACT = 1
    const val STYLE_POSTER = 2
    val CARD_STYLE_NAMES = listOf("Classic", "Compact", "Poster")

    /** Look of the island's "Update found" card. Loaded from prefs by [loadCardStyle]. */
    @Volatile
    var cardStyle: Int = STYLE_CLASSIC
        private set

    fun loadCardStyle(context: Context) {
        val v = prefs(context).getInt(KEY_CARD_STYLE, STYLE_CLASSIC)
        cardStyle = if (v in 0..2) v else STYLE_CLASSIC
    }

    fun setCardStyle(context: Context, style: Int) {
        cardStyle = style.coerceIn(0, 2)
        prefs(context).edit().putInt(KEY_CARD_STYLE, cardStyle).apply()
    }
    private const val DEFAULT_INTERVAL_MIN = 24 * 60

    /** Choices shown in Settings, in minutes. */
    val INTERVAL_OPTIONS_MIN = listOf(30, 60, 5 * 60, 10 * 60, 12 * 60, 24 * 60)

    fun intervalLabel(min: Int): String = if (min < 60) "$min min" else "${min / 60} h"

    fun intervalMinutes(context: Context): Int {
        val v = prefs(context).getInt(KEY_INTERVAL_MIN, DEFAULT_INTERVAL_MIN)
        return if (v in INTERVAL_OPTIONS_MIN) v else DEFAULT_INTERVAL_MIN
    }

    fun setIntervalMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_INTERVAL_MIN, minutes).apply()
    }
    private const val INSTALL_ACTION = "com.diamantes_lab.dyna_notch.UPDATE_INSTALL_STATUS"

    // ---- UI state (read by Compose) ----
    var info by mutableStateOf<UpdateInfo?>(null)
        private set
    var dialogVisible by mutableStateOf(false)
        private set
    var checking by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    var installing by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var installMessage by mutableStateOf("")
        private set

    private var receiver: BroadcastReceiver? = null

    /** Set by the island service: called when an automatic check finds a new release to announce. */
    var onUpdateFound: ((UpdateInfo) -> Unit)? = null

    private fun prefs(context: Context) =
        context.getSharedPreferences(IslandEventContract.PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun currentVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (_: Exception) {
        ""
    }

    // ---------------------------------------------------------
    // CHECK
    // ---------------------------------------------------------

    /** Runs on app start: checks at most once per chosen interval, skips while "remind me later" is active. */
    suspend fun checkAutomatically(context: Context) {
        if (!isEnabled(context)) return
        val now = System.currentTimeMillis()
        val p = prefs(context)
        if (now < p.getLong(KEY_SNOOZE_UNTIL, 0L)) return
        if (now - p.getLong(KEY_LAST_CHECK, 0L) < intervalMinutes(context) * 60_000L) return
        check(context, manual = false)
    }

    /** [manual] = user pressed "Check now": always asks GitHub and reports the result. */
    suspend fun check(context: Context, manual: Boolean) {
        if (checking) return
        checking = true
        if (manual) status = "Checking…"
        try {
            val latest = withContext(Dispatchers.IO) { fetchLatest() }
            prefs(context).edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
            val current = currentVersion(context)
            if (latest != null && isNewerVersion(latest.tag, current)) {
                info = latest
                dialogVisible = true
                status = "Update available: v${latest.versionName}"
                if (!manual) announce(context, latest)
            } else if (manual) {
                status = "You're up to date (v$current)."
            }
        } catch (_: Exception) {
            if (manual) status = "Couldn't reach GitHub. Check your connection and try again."
        } finally {
            checking = false
        }
    }

    /** Tells the island once per version (and again after 12 h if still not updated). */
    private fun announce(context: Context, latest: UpdateInfo) {
        val callback = onUpdateFound ?: return
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val same = p.getString(KEY_ANNOUNCED_TAG, "") == latest.tag
        if (same && now - p.getLong(KEY_ANNOUNCED_AT, 0L) < REANNOUNCE_MS) return
        p.edit().putString(KEY_ANNOUNCED_TAG, latest.tag).putLong(KEY_ANNOUNCED_AT, now).apply()
        callback(latest)
    }

    private fun fetchLatest(): UpdateInfo? {
        val url = URL("https://api.github.com/repos/$OWNER/$REPO/releases/latest")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "DynaNotch-Updater")
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null // no public release yet
            if (code !in 200..299) throw IOException("HTTP $code")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val tag = json.optString("tag_name")
            if (tag.isBlank()) return null

            var assetName: String? = null
            var assetUrl: String? = null
            var assetSize = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        assetName = name
                        assetUrl = asset.optString("browser_download_url").ifBlank { null }
                        assetSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            return UpdateInfo(
                tag = tag,
                versionName = versionLabel(tag),
                title = json.optString("name").ifBlank { tag },
                notes = cleanReleaseNotes(json.optString("body")),
                pageUrl = json.optString("html_url").ifBlank {
                    "https://github.com/$OWNER/$REPO/releases/latest"
                },
                assetName = assetName,
                assetUrl = assetUrl,
                assetSize = assetSize
            )
        } finally {
            connection.disconnect()
        }
    }

    fun dismiss() {
        dialogVisible = false
    }

    /** Re-opens the update screen (Settings → "View update"). */
    fun showDialog() {
        if (info != null) dialogVisible = true
    }

    /** "No thanks, remind me in 24 hours". */
    fun snooze(context: Context) {
        prefs(context).edit()
            .putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + DAY_MS)
            .apply()
        dialogVisible = false
    }

    fun openReleasePage(context: Context) {
        val page = info?.pageUrl ?: "https://github.com/$OWNER/$REPO/releases/latest"
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    // ---------------------------------------------------------
    // INSTALL
    // ---------------------------------------------------------

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /** Opens Android's "Install unknown apps" page for Dyna-Notch. */
    fun openInstallPermissionSettings(context: Context) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    /** Downloads the release APK into a PackageInstaller session and asks Android to install it. */
    suspend fun downloadAndInstall(context: Context) {
        val update = info ?: return
        if (installing) return
        val url = update.assetUrl
        if (url == null) {
            installMessage = "This release has no APK attached. Use \"Open release page\"."
            return
        }
        if (!canInstallPackages(context)) {
            installMessage = "Allow installs from Dyna-Notch, come back and press Install again."
            openInstallPermissionSettings(context)
            return
        }

        val app = context.applicationContext
        installing = true
        progress = 0f
        installMessage = "Downloading…"
        try {
            withContext(Dispatchers.IO) { streamIntoSession(app, update, url) }
            if (installing) installMessage = "Downloaded. Confirm the install on the next screen."
        } catch (e: Exception) {
            installing = false
            installMessage = "Download failed: ${e.message ?: "unknown error"}"
        }
    }

    private fun streamIntoSession(context: Context, update: UpdateInfo, url: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (update.assetSize > 0) params.setSize(update.assetSize)

        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.setRequestProperty("User-Agent", "DynaNotch-Updater")
                connection.connect()
                if (connection.responseCode !in 200..299) {
                    throw IOException("HTTP ${connection.responseCode}")
                }
                val total = connection.contentLengthLong.takeIf { it > 0 } ?: update.assetSize
                connection.inputStream.use { input ->
                    session.openWrite("dynanotch-update.apk", 0, if (total > 0) total else -1).use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            done += read
                            if (total > 0) progress = (done.toFloat() / total).coerceIn(0f, 1f)
                        }
                        session.fsync(out)
                    }
                }
            } finally {
                connection.disconnect()
            }

            registerStatusReceiver(context)
            val statusIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent(INSTALL_ACTION).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            progress = 1f
            session.commit(statusIntent.intentSender)
        } catch (e: Exception) {
            try {
                session.abandon()
            } catch (_: Exception) {
            }
            throw e
        } finally {
            session.close()
        }
    }

    private fun registerStatusReceiver(context: Context) {
        if (receiver != null) return
        val app = context.applicationContext
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        @Suppress("DEPRECATION")
                        val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                        if (confirm != null) {
                            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            try {
                                ctx.startActivity(confirm)
                            } catch (_: Exception) {
                                installing = false
                                installMessage = "Couldn't open the install screen. Use \"Open release page\"."
                            }
                        }
                    }
                    PackageInstaller.STATUS_SUCCESS -> {
                        installing = false
                        installMessage = "Installed."
                        unregisterStatusReceiver(ctx)
                    }
                    PackageInstaller.STATUS_FAILURE_ABORTED -> {
                        installing = false
                        installMessage = "Install cancelled."
                        unregisterStatusReceiver(ctx)
                    }
                    else -> {
                        installing = false
                        val reason = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                        installMessage = "Install failed" + if (reason.isNullOrBlank()) "." else ": $reason"
                        unregisterStatusReceiver(ctx)
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.registerReceiver(r, IntentFilter(INSTALL_ACTION), Context.RECEIVER_NOT_EXPORTED)
        } else {
            app.registerReceiver(r, IntentFilter(INSTALL_ACTION))
        }
        receiver = r
    }

    private fun unregisterStatusReceiver(context: Context) {
        val r = receiver ?: return
        try {
            context.applicationContext.unregisterReceiver(r)
        } catch (_: Exception) {
        }
        receiver = null
    }
}

// ---------------------------------------------------------
// Helpers
// ---------------------------------------------------------

private val VERSION_REGEX = Regex("(\\d+(?:\\.\\d+)*)([a-zA-Z]?)")

private class ParsedVersion(val numbers: List<Long>, val letter: Char)

/**
 * Finds the first version in a tag or versionName, ignoring any text around it:
 * "Dyna-notchv1.2m" -> 1.2 + letter m, "v1.2.3-beta" -> 1.2.3. Null when there is no digit.
 */
private fun parseVersion(text: String): ParsedVersion? {
    val match = VERSION_REGEX.find(text) ?: return null
    val numbers = match.groupValues[1].split('.').mapNotNull { it.toLongOrNull() }
    val letter = match.groupValues[2].lowercase().firstOrNull() ?: '\u0000'
    return ParsedVersion(numbers, letter)
}

/** The part of a tag to show to the user: "Dyna-notchv1.2m" -> "1.2m". */
internal fun versionLabel(tag: String): String =
    VERSION_REGEX.find(tag)?.value ?: tag.trim()

/**
 * True only when [remote] has a version number and it is higher than [local].
 * Numbers are compared first (1.2 < 1.10), then the trailing letter (1.2 < 1.2a < 1.2m).
 */
internal fun isNewerVersion(remote: String, local: String): Boolean {
    val r = parseVersion(remote) ?: return false
    val l = parseVersion(local)
    val localNumbers = l?.numbers.orEmpty()
    for (i in 0 until maxOf(r.numbers.size, localNumbers.size)) {
        val a = r.numbers.getOrElse(i) { 0L }
        val b = localNumbers.getOrElse(i) { 0L }
        if (a != b) return a > b
    }
    return r.letter > (l?.letter ?: '\u0000')
}

/** GitHub release notes are Markdown; show them as plain text with bullet dots. */
internal fun cleanReleaseNotes(markdown: String): String {
    val lines = markdown.replace("\r", "").lines().map { raw ->
        var line = raw.trim()
        line = line.replace(Regex("^#{1,6}\\s*"), "")
        line = line.replace(Regex("^[-*+]\\s+"), "• ")
        line = line.replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
        line.replace("**", "").replace("__", "").replace("`", "")
    }
    return lines.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim().take(1800)
}

internal fun formatMegabytes(bytes: Long): String =
    if (bytes <= 0) "" else String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)
