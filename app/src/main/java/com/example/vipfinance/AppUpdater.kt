package com.example.vipfinance

import android.app.Activity
import android.content.Intent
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
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

sealed class UpdateUiState {
    data object Hidden : UpdateUiState()
    data object Checking : UpdateUiState()
    data class UpToDate(val currentVersion: String) : UpdateUiState()
    data class Available(
        val version: String,
        val sizeBytes: Long,
        val releaseNotes: String,
        val downloadUrl: String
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
    private const val APK_NAME = "VIP-Finance.apk"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val cancelRequested = AtomicBoolean(false)

    var uiState by mutableStateOf<UpdateUiState>(UpdateUiState.Hidden)
        private set

    fun dismiss() {
        val current = uiState
        if (current is UpdateUiState.Downloading) {
            uiState = current.copy(inBackground = true)
        } else {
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
        cancelRequested.set(true)
        uiState = UpdateUiState.Hidden
    }

    fun checkAndOffer(activity: Activity) {
        val prefs = activity.getSharedPreferences("vip_updater", Activity.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_check", 0L)
        if (now - last < CHECK_INTERVAL_MS) return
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

    private fun postState(state: UpdateUiState) {
        mainHandler.post { uiState = state }
    }

    private fun checkForUpdate(activity: Activity, manual: Boolean) {
        Thread {
            try {
                val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 12000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "VIP-Finance-Android")
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    if (manual) postState(UpdateUiState.Error("Сервер обновлений временно недоступен (код ${connection.responseCode})."))
                    return@Thread
                }
                val json = connection.inputStream.bufferedReader().use { it.readText() }
                activity.getSharedPreferences("vip_updater", Activity.MODE_PRIVATE)
                    .edit().putLong("last_check", System.currentTimeMillis()).apply()

                val releases = JSONArray(json)
                var release: JSONObject? = null
                var remoteVersion = ""
                for (i in 0 until releases.length()) {
                    val candidate = releases.optJSONObject(i) ?: continue
                    if (candidate.optBoolean("draft") || candidate.optBoolean("prerelease")) continue
                    val candidateTag = candidate.optString("tag_name")
                    val candidateVersion = candidateTag.removePrefix("v").trim()
                    if (candidateVersion.isBlank()) continue
                    if (release == null || isNewerVersion(candidateVersion, remoteVersion)) {
                        release = candidate
                        remoteVersion = candidateVersion
                    }
                }
                if (release == null) {
                    if (manual) postState(UpdateUiState.Error("Опубликованные релизы пока не найдены."))
                    return@Thread
                }
                if (!isNewerVersion(remoteVersion, BuildConfig.VERSION_NAME)) {
                    if (manual) postState(UpdateUiState.UpToDate(BuildConfig.VERSION_NAME))
                    return@Thread
                }
                val assets = release.optJSONArray("assets")
                var downloadUrl: String? = null
                var assetSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name") == APK_NAME) {
                            downloadUrl = asset.optString("browser_download_url")
                            assetSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }
                if (downloadUrl.isNullOrBlank()) {
                    if (manual) postState(UpdateUiState.Error("Файл обновления APK пока не прикреплён к релизу."))
                    return@Thread
                }
                val notes = release.optString("body", "").trim()
                postState(
                    UpdateUiState.Available(
                        version = remoteVersion,
                        sizeBytes = assetSize,
                        releaseNotes = notes,
                        downloadUrl = downloadUrl
                    )
                )
            } catch (_: Exception) {
                if (manual) postState(UpdateUiState.Error("Не удалось проверить обновления. Проверьте интернет-соединение."))
            }
        }.start()
    }

    fun startDownload(activity: Activity, version: String, url: String, expectedSize: Long, releaseNotes: String) {
        cancelRequested.set(false)
        postState(
            UpdateUiState.Downloading(
                version = version,
                downloadedBytes = 0L,
                totalBytes = expectedSize,
                speedBytesPerSec = 0L,
                etaSeconds = 0L,
                releaseNotes = releaseNotes,
                inBackground = false
            )
        )
        Thread {
            try {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 30000
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "VIP-Finance-Android")
                }
                if (connection.responseCode !in 200..299) {
                    postState(UpdateUiState.Error("Ошибка загрузки обновления (код ${connection.responseCode})."))
                    return@Thread
                }
                val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: expectedSize
                val apk = File(activity.cacheDir, APK_NAME)
                val buffer = ByteArray(16 * 1024)
                var downloaded = 0L
                val startTime = System.currentTimeMillis()
                var lastUiUpdate = 0L

                connection.inputStream.use { input ->
                    apk.outputStream().use { output ->
                        while (true) {
                            if (cancelRequested.get()) {
                                runCatching { apk.delete() }
                                return@Thread
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate >= 120L) {
                                lastUiUpdate = now
                                val elapsedSec = ((now - startTime).coerceAtLeast(1L)) / 1000.0
                                val speed = (downloaded / elapsedSec).toLong()
                                val eta = if (totalBytes > downloaded && speed > 0L) (totalBytes - downloaded) / speed else 0L
                                val bg = (uiState as? UpdateUiState.Downloading)?.inBackground ?: false
                                postState(
                                    UpdateUiState.Downloading(
                                        version = version,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        etaSeconds = eta,
                                        releaseNotes = releaseNotes,
                                        inBackground = bg
                                    )
                                )
                            }
                        }
                    }
                }
                if (cancelRequested.get()) {
                    runCatching { apk.delete() }
                    return@Thread
                }
                postState(UpdateUiState.ReadyToInstall(version = version, apkFile = apk, releaseNotes = releaseNotes))
                mainHandler.post { installApk(activity, apk) }
            } catch (_: Exception) {
                if (!cancelRequested.get()) {
                    postState(UpdateUiState.Error("Не удалось скачать обновление. Попробуйте ещё раз."))
                }
            }
        }.start()
    }

    fun installApk(activity: Activity, apk: File) {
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

    private fun isNewerVersion(remote: String, current: String): Boolean {
        fun parts(v: String) = v.split(".", "-", "_").map { it.toIntOrNull() ?: 0 }
        val a = parts(remote)
        val b = parts(current)
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
