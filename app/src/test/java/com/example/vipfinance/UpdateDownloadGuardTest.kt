package com.example.vipfinance

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
class UpdateDownloadGuardTest {
    private val digest = "0ce214a381141f5dd308c96ae6a3b033d62026a4c4eb6fa218ec9e0d0bab3cf8"
    private fun release(tag: String, state: String = "uploaded", draft: Boolean = false, pre: Boolean = false,
                        hash:String = "sha256:$digest", size: Long = 90941911,
                        url: String = "https://github.com/kulikartemtop-hash/vip-finance-android/releases/download/$tag/VIP-Finance.apk") =
        JSONObject().put("tag_name",tag).put("draft",draft).put("prerelease",pre)
            .put("assets",JSONArray().put(JSONObject().put("name","VIP-Finance.apk").put("state",state)
                .put("size",size).put("digest",hash).put("browser_download_url",url)))
    @Test fun onlyStableCompleteExactAssetIsSelected() {
        val response = JSONArray().put(release("v99.0.0",draft=true))
            .put(release("v100.0.0",pre=true)).put(release("v18.9.0",state="starter"))
            .put(release("v18.8.0",hash="")).put(release("v18.7.0",url="https://example.invalid/VIP-Finance.apk"))
            .put(release("malformed99.0.0")).put(release("v18.5.0")).put(release("v18.6.0"))
        val best = newestPublishedUpdate(response)
        assertEquals("18.6.0", best?.version)
        assertEquals(digest, best?.sha256)
        assertEquals(90941911L,best?.size)
        assertTrue(compareUpdateVersions("18.10.0","18.7.0")==1)
        assertEquals(0,compareUpdateVersions("v18.6.0","18.6.0"))
        assertNull(compareUpdateVersions("18.6.0-beta","18.6.0"))
        assertNull(newestPublishedUpdate(JSONArray().put(release("v18.9.0",size=0))))
    }
    @Test fun installerRequiresSamePackageSignerAndStrictUpgrade() {
        val installed = UpdateIdentity("com.example.vipfinance","18.6.0",1860,setOf("cert-old"))
        val incoming = installed.copy(versionName="18.7.0",versionCode=1870)
        assertTrue(matchesUpdateIdentity(installed,incoming,"18.7.0"))
        assertFalse(matchesUpdateIdentity(installed,incoming.copy(packageName="other.app"),"18.7.0"))
        assertFalse(matchesUpdateIdentity(installed,incoming.copy(signers=setOf("cert-other")),"18.7.0"))
        assertFalse(matchesUpdateIdentity(installed.copy(signers=emptySet()),incoming.copy(signers=emptySet()),"18.7.0"))
        assertFalse(matchesUpdateIdentity(installed,incoming.copy(versionCode=1860),"18.7.0"))
        assertFalse(matchesUpdateIdentity(installed,incoming.copy(versionName="18.8.0"),"18.7.0"))
    }
    @Test fun hashSizeAndCancellationAreRequired() {
        val bytes = ByteArray(150000) { (it % 251).toByte() }
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        fun check(input: ByteArray, expected: Long = bytes.size.toLong(), hash: String = sha,
                  active: () -> Boolean = {true}, progress: (Long) -> Unit = {}) =
            ByteArrayOutputStream().let { out ->
                val verified = copyVerifiedUpdate(ByteArrayInputStream(input),out,expected,hash,active,progress)
                verified to out.toByteArray()
            }
        var progress = 0L
        val good = check(bytes,progress={progress = it})
        assertTrue(good.first)
        assertArrayEquals(bytes,good.second)
        assertEquals(bytes.size.toLong(),progress)
        assertFalse(check(bytes.copyOf(bytes.size-1)).first)
        assertFalse(check(bytes.copyOf(bytes.size+1)).first)
        assertFalse(check(bytes.copyOf().apply { this[42]=99 }).first)
        assertFalse(check(bytes,hash="").first)
        var running = true
        assertFalse(check(bytes,active={running},progress={running=false}).first)
    }
}
