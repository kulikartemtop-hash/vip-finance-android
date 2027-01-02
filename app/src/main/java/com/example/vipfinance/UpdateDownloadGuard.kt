package com.example.vipfinance

import org.json.JSONArray
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal const val UPDATE_APK_NAME = "VIP-Finance.apk"
private const val RELEASE_ROOT = "https://github.com/kulikartemtop-hash/vip-finance-android/releases/download/"
private const val MAX_APK_BYTES = 512L * 1024 * 1024
private val RELEASE_TAG = Regex("^v?(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})$")
private val HEX_SHA256 = Regex("^sha256:[a-f0-9]{64}$")

internal data class PublishedUpdate(
    val version: String, val size: Long, val sha256: String, val url: String, val notes: String
)

internal fun compareUpdateVersions(a: String, b: String): Int? {
    fun parts(value: String) = RELEASE_TAG.matchEntire(value)?.groupValues?.drop(1)?.map { it.toInt() }
    val left = parts(a) ?: return null
    val right = parts(b) ?: return null
    return (0..2).map { left[it].compareTo(right[it]) }.firstOrNull { it != 0 } ?: 0
}

/** Only an uploaded, complete APK for this repository and a normal stable version can be offered. */
internal fun newestPublishedUpdate(releases: JSONArray): PublishedUpdate? {
    var best: PublishedUpdate? = null
    for (i in 0 until releases.length()) {
        val release = releases.optJSONObject(i) ?: continue
        if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
        val tag = release.optString("tag_name")
        if (!RELEASE_TAG.matches(tag)) continue
        val assets = release.optJSONArray("assets") ?: continue
        val expectedUrl = "$RELEASE_ROOT$tag/$UPDATE_APK_NAME"
        for (j in 0 until assets.length()) {
            val asset = assets.optJSONObject(j) ?: continue
            if (asset.optString("name") != UPDATE_APK_NAME || asset.optString("state") != "uploaded") continue
            val size = asset.optLong("size")
            val digest = asset.optString("digest")
            if (size !in 1..MAX_APK_BYTES || !HEX_SHA256.matches(digest) ||
                asset.optString("browser_download_url") != expectedUrl) continue
            val version = tag.removePrefix("v")
            if (best == null || compareUpdateVersions(version, best.version) == 1) {
                best = PublishedUpdate(version, size, digest.removePrefix("sha256:"), expectedUrl, release.optString("body").trim())
            }
        }
    }
    return best
}

/** Stream to a private temporary file, abort on truncation/overrun/cancellation or hash mismatch. */
internal fun copyVerifiedUpdate(input: InputStream, output: OutputStream, expectedSize: Long, sha256: String,
                                active: () -> Boolean, progress: (Long) -> Unit): Boolean {
    if (expectedSize !in 1..MAX_APK_BYTES || !HEX_SHA256.matches("sha256:$sha256")) return false
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (active()) {
        val n = input.read(buffer)
        if (n < 0) break
        if (n == 0) continue
        if (total + n > expectedSize) return false
        output.write(buffer,0,n)
        digest.update(buffer,0,n)
        total += n
        progress(total)
    }
    return active() && total == expectedSize && digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) } == sha256
}

internal data class UpdateIdentity(val packageName: String, val versionName: String?, val versionCode: Long, val signers: Set<String>)

internal fun matchesUpdateIdentity(installed: UpdateIdentity, incoming: UpdateIdentity, expectedVersion: String): Boolean =
    incoming.packageName == installed.packageName && incoming.versionName == expectedVersion &&
        incoming.versionCode > installed.versionCode && installed.signers.isNotEmpty() &&
        incoming.signers == installed.signers
