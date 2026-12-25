package com.example

import com.example.data.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateManagerTest {

    @Test
    fun parseRepoSlug_acceptsSlugAndFullUrls() {
        assertEquals(
            AppUpdateManager.DEFAULT_REPO_SLUG,
            AppUpdateManager.parseRepoSlug("https://github.com/RJBinu/Shop-Ticker/releases")
        )
        assertEquals("rijaz/shop-ticker", AppUpdateManager.parseRepoSlug("rijaz/shop-ticker"))
        assertEquals(
            "rijaz/shop-ticker",
            AppUpdateManager.parseRepoSlug("https://github.com/rijaz/shop-ticker")
        )
        assertEquals(
            "rijaz/shop-ticker",
            AppUpdateManager.parseRepoSlug("https://github.com/rijaz/shop-ticker/releases/latest")
        )
        assertEquals(
            "rijaz/shop-ticker",
            AppUpdateManager.parseRepoSlug("github.com/rijaz/shop-ticker.git")
        )
        assertNull(AppUpdateManager.parseRepoSlug("just-one-segment"))
        assertNull(AppUpdateManager.parseRepoSlug("   "))
    }

    @Test
    fun isNewerVersion_handlesSemanticAndBuildTags() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.0.5", "1.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.0.10", "1.0.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "1.9.99"))

        assertFalse(AppUpdateManager.isNewerVersion("v1.0.5", "1.0.5"))
        assertFalse(AppUpdateManager.isNewerVersion("1.0.4", "1.0.5"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.0", "1.0.0"))
    }

    @Test
    fun parseReleaseJson_extractsApkAssetAndReleaseUrl() {
        val sampleJson = """
            {
              "tag_name": "v1.0.12",
              "name": "v1.0.12",
              "body": "Added update checker and light contrast boost",
              "html_url": "https://github.com/rijaz/shop-ticker/releases/tag/v1.0.12",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/rijaz/shop-ticker/releases/download/v1.0.12/checksums.txt"
                },
                {
                  "name": "shopticker 1.0.12.apk",
                  "size": 14500000,
                  "browser_download_url": "https://github.com/rijaz/shop-ticker/releases/download/v1.0.12/shopticker%201.0.12.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = AppUpdateManager.parseReleaseJson(sampleJson, "rijaz/shop-ticker")
        assertEquals("v1.0.12", parsed.tagName)
        assertEquals(
            "https://github.com/rijaz/shop-ticker/releases/tag/v1.0.12",
            parsed.releasePageUrl
        )
        assertEquals("shopticker 1.0.12.apk", parsed.apkFileName)
        assertEquals(
            "https://github.com/rijaz/shop-ticker/releases/download/v1.0.12/shopticker%201.0.12.apk",
            parsed.apkDownloadUrl
        )
        assertEquals(14500000L, parsed.apkSizeBytes)
    }

    @Test
    fun parseTagFromReleaseUrl_extractsTagOrReturnsNull() {
        assertEquals(
            "v1.0.19",
            AppUpdateManager.parseTagFromReleaseUrl(
                "https://github.com/RJBinu/Shop-Ticker/releases/tag/v1.0.19"
            )
        )
        assertEquals(
            "v1.0.19+build",
            AppUpdateManager.parseTagFromReleaseUrl(
                "https://github.com/RJBinu/Shop-Ticker/releases/tag/v1.0.19%2Bbuild?foo=bar"
            )
        )
        assertNull(
            AppUpdateManager.parseTagFromReleaseUrl(
                "https://github.com/RJBinu/Shop-Ticker/releases"
            )
        )
    }

    @Test
    fun parseApkAssetFromExpandedAssetsHtml_findsApkAssetLink() {
        val sampleHtml = """
            <ul>
              <li>
                <a href="/RJBinu/Shop-Ticker/releases/download/v1.0.19/checksums.txt">checksums</a>
              </li>
              <li>
                <a href="/RJBinu/Shop-Ticker/releases/download/v1.0.19/Shop%20Ticker-1.0.19.apk">apk</a>
              </li>
            </ul>
        """.trimIndent()

        val asset = AppUpdateManager.parseApkAssetFromExpandedAssetsHtml(
            sampleHtml,
            AppUpdateManager.DEFAULT_REPO_SLUG
        )
        assertEquals("Shop Ticker-1.0.19.apk", asset?.fileName)
        assertEquals(
            "https://github.com/RJBinu/Shop-Ticker/releases/download/v1.0.19/Shop%20Ticker-1.0.19.apk",
            asset?.downloadUrl
        )

        val externalOnlyHtml = """
            <a href="https://evil.example.com/RJBinu/Shop-Ticker/releases/download/v1.0.19/app.apk">bad</a>
        """.trimIndent()
        assertNull(
            AppUpdateManager.parseApkAssetFromExpandedAssetsHtml(
                externalOnlyHtml,
                AppUpdateManager.DEFAULT_REPO_SLUG
            )
        )
    }

    @Test
    fun formatRateLimitOrForbiddenMessage_usesFriendlyMessageFor403And429() {
        val msg403 = AppUpdateManager.formatRateLimitOrForbiddenMessage(403)
        val msg429 = AppUpdateManager.formatRateLimitOrForbiddenMessage(429)
        assertTrue(msg403.contains("rate limit", ignoreCase = true))
        assertTrue(msg429.contains("rate limit", ignoreCase = true))
        assertFalse(msg403.contains("HTTP 403"))
    }
}
