package com.noob.music.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.noob.music.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/** Metadata for a newer APK published on GitHub (via `update.json` or GitHub Releases API). */
data class UpdateRelease(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val releaseUrl: String,
    val sha256: String?,
    val sizeBytes: Long,
    val changelogLines: List<String>,
    val forceUpdate: Boolean,
)

enum class UpdateStage {
    Idle,
    Checking,
    UpToDate,
    Available,
    Downloading,
    Verifying,
    ReadyToInstall,
    Failed,
}

data class UpdateUiState(
    val stage: UpdateStage = UpdateStage.Idle,
    val visible: Boolean = false,
    val installedVersion: String = "",
    val installedVersionCode: Long = 0L,
    val release: UpdateRelease? = null,
    val progressPercent: Int = 0,
    val autoCheck: Boolean = true,
    val errorRes: Int? = null,
    val needsInstallPermission: Boolean = false,
)

/**
 * Zero-backend GitHub updater for Namaste.
 *
 * Checks `update.json` on GitHub Raw first (no API rate limit; supports forceUpdate, SHA-256,
 * and changelog lines), then falls back to the GitHub Releases API if `update.json` fails.
 * Every downloaded APK is checked for package name, higher versionCode, optional SHA-256,
 * and matching signing certificate before handing off to Android's package installer.
 */
object AppUpdater {
    const val REPO_OWNER = "Prashxonline"
    const val REPO_NAME = "Namaste"
    const val REPO_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
    const val RELEASES_URL = "$REPO_URL/releases/latest"
    private const val UPDATE_JSON_URL =
        "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/main/update.json"
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private const val PREFS_NAME = "updater"
    private const val KEY_AUTO_CHECK = "auto_check"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_SKIPPED_CODE = "skipped_version_code"

    private const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // max twice a day
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 5
    private const val EXTRA_SPACE_BUFFER_BYTES = 16L * 1024L * 1024L
    private const val APK_FILE_NAME = "Namaste-update.apk"

    private val ALLOWED_APK_HOSTS = setOf(
        "github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var downloadedApk: File? = null

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val (name, code) = currentVersion(app)
        _state.update {
            it.copy(
                installedVersion = name,
                installedVersionCode = code,
                autoCheck = prefs.getBoolean(KEY_AUTO_CHECK, true),
            )
        }
    }

    fun setAutoCheck(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_CHECK, enabled)
            .apply()
        _state.update { it.copy(autoCheck = enabled) }
    }

    /** Silent check run on app open at most twice a day when `auto_check` is enabled. */
    fun autoCheck(context: Context) {
        val app = context.applicationContext
        init(app)
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_AUTO_CHECK, true)) return
        val last = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        if (System.currentTimeMillis() - last < AUTO_CHECK_INTERVAL_MS) return
        check(app, manual = false)
    }

    /** Manual or automatic check. Manual checks always ignore skipped versions and show the result. */
    fun check(context: Context, manual: Boolean) {
        val app = context.applicationContext
        if (checkJob?.isActive == true) return
        if (downloadJob?.isActive == true) {
            if (manual) _state.update { it.copy(visible = true) }
            return
        }
        init(app)
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val (installedName, installedCode) = currentVersion(app)
        _state.update {
            it.copy(
                stage = UpdateStage.Checking,
                errorRes = null,
                installedVersion = installedName,
                installedVersionCode = installedCode,
            )
        }
        checkJob = scope.launch {
            try {
                val release = fetchFromUpdateJson(installedCode) ?: fetchFromReleasesApi(installedCode)
                prefs.edit().putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis()).apply()

                if (release == null || release.versionCode <= installedCode) {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.UpToDate,
                            release = null,
                            visible = false,
                            errorRes = null,
                        )
                    }
                    return@launch
                }

                val skippedCode = prefs.getLong(KEY_SKIPPED_CODE, 0L)
                val shouldShow = manual || release.forceUpdate || release.versionCode != skippedCode
                _state.update {
                    it.copy(
                        stage = UpdateStage.Available,
                        release = release,
                        visible = shouldShow,
                        progressPercent = 0,
                        errorRes = null,
                        needsInstallPermission = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        stage = UpdateStage.Failed,
                        errorRes = R.string.update_failed,
                        visible = if (manual) it.visible else false,
                    )
                }
            }
        }
    }

    fun showSheet() {
        if (_state.value.release != null) {
            _state.update { it.copy(visible = true) }
        }
    }

    fun dismissLater() {
        val current = _state.value
        if (current.release?.forceUpdate == true) return
        _state.update { it.copy(visible = false) }
    }

    fun skipCurrentVersion(context: Context) {
        val current = _state.value
        val release = current.release ?: return
        if (release.forceUpdate) return
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SKIPPED_CODE, release.versionCode)
            .apply()
        _state.update { it.copy(visible = false) }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _state.update {
            val hasRelease = it.release != null
            it.copy(
                stage = if (hasRelease) UpdateStage.Available else UpdateStage.Idle,
                progressPercent = 0,
                errorRes = null,
            )
        }
    }

    fun startDownload(context: Context) {
        val app = context.applicationContext
        val release = _state.value.release ?: return
        if (downloadJob?.isActive == true) return
        if (!isAllowedApkUrl(release.apkUrl)) {
            _state.update { it.copy(stage = UpdateStage.Failed, errorRes = R.string.update_err_invalid) }
            return
        }

        _state.update {
            it.copy(
                stage = UpdateStage.Downloading,
                progressPercent = 0,
                errorRes = null,
                needsInstallPermission = false,
            )
        }

        downloadJob = scope.launch {
            val updatesDir = File(app.cacheDir, "updates").apply { mkdirs() }
            val partFile = File(updatesDir, "$APK_FILE_NAME.part")
            val apkFile = File(updatesDir, APK_FILE_NAME)
            try {
                val stat = StatFs(updatesDir.absolutePath)
                val needed = (release.sizeBytes.coerceAtLeast(10L * 1024L * 1024L)) + EXTRA_SPACE_BUFFER_BYTES
                if (stat.availableBytes < needed) {
                    _state.update { it.copy(stage = UpdateStage.Failed, errorRes = R.string.update_err_storage) }
                    return@launch
                }

                partFile.delete()
                val conn = openSafeConnection(release.apkUrl, accept = "application/octet-stream", enforceApkHost = true)
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        _state.update { it.copy(stage = UpdateStage.Failed, errorRes = R.string.update_err_network) }
                        return@launch
                    }
                    val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.sizeBytes
                    var copied = 0L
                    var lastPct = -1
                    val buf = ByteArray(16 * 1024)
                    conn.inputStream.use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                kotlin.coroutines.coroutineContext.ensureActive()
                                output.write(buf, 0, read)
                                copied += read
                                if (total > 0L) {
                                    val pct = ((copied * 100L) / total).toInt().coerceIn(0, 99)
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        _state.update { it.copy(progressPercent = pct) }
                                    }
                                }
                            }
                            output.fd.sync()
                        }
                    }
                } finally {
                    conn.disconnect()
                }

                _state.update { it.copy(stage = UpdateStage.Verifying, progressPercent = 100) }
                val verifyErr = verifyApk(app, partFile, release)
                if (verifyErr != null) {
                    partFile.delete()
                    _state.update { it.copy(stage = UpdateStage.Failed, errorRes = verifyErr) }
                    return@launch
                }

                if (apkFile.exists()) apkFile.delete()
                if (!partFile.renameTo(apkFile)) {
                    partFile.copyTo(apkFile, overwrite = true)
                    partFile.delete()
                }
                downloadedApk = apkFile

                val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                    app.packageManager.canRequestPackageInstalls()
                _state.update {
                    it.copy(
                        stage = UpdateStage.ReadyToInstall,
                        progressPercent = 100,
                        errorRes = null,
                        needsInstallPermission = !canInstall,
                    )
                }
            } catch (e: CancellationException) {
                partFile.delete()
                throw e
            } catch (_: Throwable) {
                partFile.delete()
                _state.update { it.copy(stage = UpdateStage.Failed, errorRes = R.string.update_err_network) }
            }
        }
    }

    /** Opens the system installer for the verified update APK, or the unknown-sources permission screen. */
    fun installUpdate(context: Context) {
        val app = context.applicationContext
        val apkFile = downloadedApk ?: File(app.cacheDir, "updates/$APK_FILE_NAME")
        if (!apkFile.exists()) {
            _state.update { it.copy(stage = UpdateStage.Available, errorRes = null) }
            return
        }
        val rel = _state.value.release
        if (rel == null) {
            _state.update { it.copy(stage = UpdateStage.Available, errorRes = null) }
            return
        }
        // Re-verify APK integrity (SHA-256 + package + version + signing cert) right before handing to installer.
        val verifyErr = verifyApk(app, apkFile, rel)
        if (verifyErr != null) {
            apkFile.delete()
            downloadedApk = null
            _state.update { it.copy(stage = UpdateStage.Failed, errorRes = verifyErr) }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            _state.update { it.copy(needsInstallPermission = true) }
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${app.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(intent)
            }
            return
        }

        _state.update { it.copy(needsInstallPermission = false, errorRes = null) }
        try {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(installIntent)
        } catch (_: Throwable) {
            _state.update { it.copy(errorRes = R.string.update_err_install) }
        }
    }

    fun openReleasePage(context: Context) {
        val raw = _state.value.release?.releaseUrl ?: RELEASES_URL
        val safeUrl = if (raw.startsWith("https://", ignoreCase = true)) raw else RELEASES_URL
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // No browser installed.
        }
    }

    private suspend fun fetchFromUpdateJson(installedCode: Long): UpdateRelease? = withContext(Dispatchers.IO) {
        runCatching {
            val body = httpGetString(UPDATE_JSON_URL, accept = "application/json") ?: return@runCatching null
            val json = JSONObject(body)
            val versionCode = json.optLong("versionCode", 0L)
            val versionName = json.optString("versionName", "").trim()
            val apkUrl = json.optString("apkUrl", "").trim()
            if (versionCode <= 0L || versionName.isEmpty() || !isAllowedApkUrl(apkUrl)) {
                return@runCatching null
            }
            val minVersionCode = json.optLong("minVersionCode", 0L)
            val forceFlag = json.optBoolean("forceUpdate", false) || (minVersionCode > installedCode)
            val releaseUrl = json.optString("releaseUrl", RELEASES_URL).trim().ifEmpty { RELEASES_URL }
            val sha = json.optString("sha256", "").trim().lowercase(Locale.ROOT).takeIf { it.length == 64 }
            val size = json.optLong("sizeBytes", 0L).coerceAtLeast(0L)
            val notes = mutableListOf<String>()
            val arr = json.optJSONArray("changelog")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val line = arr.optString(i, "").trim()
                    if (line.isNotEmpty()) notes.add(line)
                }
            }
            UpdateRelease(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                releaseUrl = releaseUrl,
                sha256 = sha,
                sizeBytes = size,
                changelogLines = notes.take(6),
                forceUpdate = forceFlag,
            )
        }.getOrNull()
    }

    private suspend fun fetchFromReleasesApi(installedCode: Long): UpdateRelease? = withContext(Dispatchers.IO) {
        val body = httpGetString(RELEASES_API_URL, accept = "application/vnd.github+json") ?: return@withContext null
        val json = JSONObject(body)
        val tag = json.optString("tag_name", "").trim()
        val versionName = tag.removePrefix("v").removePrefix("V").trim()
        if (versionName.isEmpty()) return@withContext null

        val assets = json.optJSONArray("assets") ?: return@withContext null
        var apkUrl = ""
        var size = 0L
        var sha: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (name.endsWith(".apk", ignoreCase = true)) {
                apkUrl = asset.optString("browser_download_url", "").trim()
                size = asset.optLong("size", 0L).coerceAtLeast(0L)
                val digest = asset.optString("digest", "")
                if (digest.startsWith("sha256:")) {
                    sha = digest.removePrefix("sha256:").trim().lowercase(Locale.ROOT).takeIf { it.length == 64 }
                }
                break
            }
        }
        if (!isAllowedApkUrl(apkUrl)) return@withContext null

        val htmlUrl = json.optString("html_url", RELEASES_URL).trim().ifEmpty { RELEASES_URL }
        val rawBody = json.optString("body", "")
        val lines = rawBody.lineSequence()
            .map { it.trim().removePrefix("- ").removePrefix("* ").trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("```") }
            .take(5)
            .toList()

        // Derive synthetic code only when higher than installed semantic version.
        val syntheticCode = if (isNewerVersionName(versionName, currentVersionNameOrEmpty())) installedCode + 1L else installedCode
        UpdateRelease(
            versionCode = syntheticCode,
            versionName = versionName,
            apkUrl = apkUrl,
            releaseUrl = htmlUrl,
            sha256 = sha,
            sizeBytes = size,
            changelogLines = lines,
            forceUpdate = false,
        )
    }

    private fun currentVersionNameOrEmpty(): String = _state.value.installedVersion

    private fun currentVersion(context: Context): Pair<String, Long> {
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val name = info.versionName.orEmpty().ifEmpty { "1.0" }
            val code = PackageInfoCompat.getLongVersionCode(info)
            name to code
        }.getOrDefault("1.0" to 0L)
    }

    private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")

    private fun verifyApk(context: Context, apkFile: File, release: UpdateRelease): Int? {
        val expectedSha = release.sha256?.lowercase(Locale.ROOT)
        if (expectedSha == null || !SHA256_REGEX.matches(expectedSha)) {
            return R.string.update_err_invalid
        }
        val actual = sha256Hex(apkFile)
        if (!actual.equals(expectedSha, ignoreCase = true)) {
            return R.string.update_err_invalid
        }

        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: return R.string.update_err_invalid
        if (archiveInfo.packageName != context.packageName) {
            return R.string.update_err_invalid
        }
        val installedInfo = pm.getPackageInfo(context.packageName, flags)
        if (PackageInfoCompat.getLongVersionCode(archiveInfo) <= PackageInfoCompat.getLongVersionCode(installedInfo)) {
            return R.string.update_err_not_update
        }

        val installedCerts = certDigests(installedInfo)
        val archiveCerts = certDigests(archiveInfo)
        if (installedCerts.isEmpty() || archiveCerts.isEmpty() || installedCerts != archiveCerts) {
            return R.string.update_err_signature
        }
        return null
    }

    private fun certDigests(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return emptySet()
            signing.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()

        return sigs.map { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isAllowedApkUrl(raw: String): Boolean {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return scheme == "https" && host in ALLOWED_APK_HOSTS
    }

    private fun httpGetString(url: String, accept: String): String? {
        val conn = openSafeConnection(url, accept)
        return try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** Follows up to [MAX_REDIRECTS] HTTPS-only redirects without allowing downgrade to HTTP or untrusted APK hosts. */
    private fun openSafeConnection(startUrl: String, accept: String, enforceApkHost: Boolean = false): HttpURLConnection {
        var current = startUrl
        repeat(MAX_REDIRECTS + 1) {
            val parsed = URL(current)
            if (!parsed.protocol.equals("https", ignoreCase = true)) {
                throw SecurityException("Non-HTTPS redirect blocked")
            }
            if (enforceApkHost && parsed.host.lowercase(Locale.ROOT) !in ALLOWED_APK_HOSTS) {
                throw SecurityException("Untrusted APK redirect host blocked")
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "Namaste-Android-Updater")
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw SecurityException("Empty redirect location")
                current = URL(parsed, location).toString()
            } else {
                return conn
            }
        }
        throw SecurityException("Too many redirects")
    }

    private fun isNewerVersionName(remote: String, local: String): Boolean {
        val r = remote.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val count = maxOf(r.size, l.size)
        for (i in 0 until count) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }
}
