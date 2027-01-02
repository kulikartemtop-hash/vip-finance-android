package com.example.vipfinance

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong

sealed class UpdateUiState {
    data object Hidden : UpdateUiState()
    data object Checking : UpdateUiState()
    data class UpToDate(val currentVersion: String) : UpdateUiState()
    data class Available(
        val version: String,
        val sizeBytes: Long,
        val releaseNotes: String,
        val downloadUrl: String,
        val sha256: String
    ) : UpdateUiState()
    data class Downloading(
        val version: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
        val etaSeconds: Long,
        val releaseNotes: String,
        val inBackground: Boolean = false
    ) : UpdateUiState()
    data class ReadyToInstall(
        val version: String,
        val apkFile: File,
        val releaseNotes: String
    ) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

object AppUpdater {
    private const val API_URL = "https://api.github.com/repos/kulikartemtop-hash/vip-finance-android/releases?per_page=30"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val requestGeneration = AtomicLong(0)

    var uiState by mutableStateOf<UpdateUiState>(UpdateUiState.Hidden)
        private set

    fun dismiss() {
        val current = uiState
        if (current is UpdateUiState.Downloading) {
            uiState = current.copy(inBackground = true)
        } else {
            requestGeneration.incrementAndGet()
            uiState = UpdateUiState.Hidden
        }
    }

    fun expandFromBackground() {
        val current = uiState
        if (current is UpdateUiState.Downloading && current.inBackground) {
            uiState = current.copy(inBackground = false)
        }
    }

    fun cancelDownload() {
        requestGeneration.incrementAndGet()
        uiState = UpdateUiState.Hidden
    }

    fun checkAndOffer(activity: Activity) {
        val prefs = activity.getSharedPreferences("vip_updater", Activity.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_check", 0L)
        if (uiState !is UpdateUiState.Hidden || now - last in 0 until CHECK_INTERVAL_MS) return
        checkForUpdate(activity, manual = false)
    }

    fun checkNow(activity: Activity) {
        if (uiState is UpdateUiState.Downloading) {
            expandFromBackground()
            return
        }
        uiState = UpdateUiState.Checking
        checkForUpdate(activity, manual = true)
    }

    private fun postState(generation: Long, state: UpdateUiState) {
        mainHandler.post { if (requestGeneration.get() == generation) uiState = state }
    }

    private fun checkForUpdate(activity: Activity, manual: Boolean) {
        val generation = requestGeneration.incrementAndGet()
        val context = activity.applicationContext
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 12000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "VIP-Finance-Android")
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    if (manual) postState(generation, UpdateUiState.Error("Сервер обновлений временно недоступен (код ${connection.responseCode})."))
                    return@Thread
                }
                val update = newestPublishedUpdate(JSONArray(connection.inputStream.bufferedReader().use { it.readText() }))
                if (requestGeneration.get() != generation) return@Thread
                if (update == null) {
                    if (manual) postState(generation, UpdateUiState.Error("Проверенные файлы обновлений пока не найдены."))
                    return@Thread
                }
                context.getSharedPreferences("vip_updater", Activity.MODE_PRIVATE)
                    .edit().putLong("last_check", System.currentTimeMillis()).apply()
                if (compareUpdateVersions(update.version, BuildConfig.VERSION_NAME) != 1) {
                    if (manual) postState(generation, UpdateUiState.UpToDate(BuildConfig.VERSION_NAME))
                    return@Thread
                }
                postState(generation, UpdateUiState.Available(update.version, update.size, update.notes, update.url, update.sha256))
            } catch (_: Exception) {
                if (manual) postState(generation, UpdateUiState.Error("Не удалось проверить обновления. Проверьте интернет-соединение."))
            } finally { connection?.disconnect() }
        }.start()
    }

    fun startDownload(activity: Activity, offered: UpdateUiState.Available) {
        // Only the currently visible offer can start a download. Per-request generation
        // prevents cancellation/retry or a late check result from reviving an old worker.
        if (uiState != offered) return
        val generation = requestGeneration.incrementAndGet()
        val initial = UpdateUiState.Downloading(offered.version, 0, offered.sizeBytes, 0, 0, offered.releaseNotes)
        uiState = initial
        val context = activity.applicationContext
        Thread {
            var connection: HttpURLConnection? = null
            var temporary: File? = null
            var keep = false
            fun active() = requestGeneration.get() == generation
            try {
                connection = (URL(offered.downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "VIP-Finance-Android")
                }
                if (connection.responseCode !in 200..299) error("http")
                val contentLength = connection.contentLengthLong
                if (contentLength >= 0 && contentLength != offered.sizeBytes) error("length")
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                val file = File.createTempFile("vip-update-", ".apk", dir)
                temporary = file
                val startTime = android.os.SystemClock.elapsedRealtime()
                var lastUiUpdate = 0L
                val verified = connection.inputStream.use { input -> file.outputStream().use { output ->
                    copyVerifiedUpdate(input, output, offered.sizeBytes, offered.sha256, ::active) { downloaded ->
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastUiUpdate >= 180L) {
                            lastUiUpdate = now
                            val speed = (downloaded / ((now - startTime).coerceAtLeast(1L) / 1000.0)).toLong()
                            val eta = if (speed > 0) (offered.sizeBytes - downloaded) / speed else 0L
                            mainHandler.post {
                                if (active()) {
                                    val old = uiState as? UpdateUiState.Downloading
                                    if (old != null) uiState = old.copy(downloadedBytes = downloaded, speedBytesPerSec = speed, etaSeconds = eta)
                                }
                            }
                        }
                    }
                } }
                if (!verified || !active()) error("integrity")
                // Even a release mistakenly carrying another app or obsolete build must
                // never reach the Android installer. Preserve the existing package and signer.
                if (!matchesInstalledPackage(context.packageManager, context.packageName, offered.version, file)) error("signature")
                if (!active()) return@Thread
                keep = true
                mainHandler.post {
                    if (!active()) { file.delete(); return@post }
                    uiState = UpdateUiState.ReadyToInstall(offered.version, file, offered.releaseNotes)
                    if (!activity.isFinishing && !activity.isDestroyed) installApk(activity, file)
                }
            } catch (_: Exception) {
                if (active()) postState(generation, UpdateUiState.Error("Не удалось скачать или проверить обновление. Попробуйте ещё раз."))
            } finally {
                connection?.disconnect()
                if (!keep) temporary?.delete()
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun matchesInstalledPackage(pm: PackageManager, packageName: String, expectedVersion: String, file: File): Boolean {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val incoming = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
        val installed = pm.getPackageInfo(packageName, flags)
        fun signers(info: PackageInfo): Set<String> =
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.signingInfo?.apkContentsSigners else info.signatures)
                ?.map { it.toCharsString() }?.toSet().orEmpty()
        fun versionCode(info: PackageInfo): Long = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        val oldSigners = signers(installed)
        return incoming.packageName == packageName && incoming.versionName == expectedVersion &&
            versionCode(incoming) > versionCode(installed) && oldSigners.isNotEmpty() && signers(incoming) == oldSigners
    }

    fun installApk(activity: Activity, apk: File) {
        if ((uiState as? UpdateUiState.ReadyToInstall)?.apkFile != apk || !apk.isFile || activity.isFinishing || activity.isDestroyed) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.packageName)))
            android.widget.Toast.makeText(activity, "Разрешите установку из этого источника и нажмите «Установить» ещё раз", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(intent)
    }

}
