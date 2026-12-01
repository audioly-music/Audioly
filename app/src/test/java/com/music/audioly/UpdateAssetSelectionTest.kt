package com.music.audioly

import com.music.audioly.data.AppUpdateChecker
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateAssetSelectionTest {

    @Test
    fun `production selection preserves verification metadata and excludes migration and TV builds`() {
        val canonical = Json.parseToJsonElement("""{"assets":[
          {"name":"Audioly-Dev-Migration.apk","state":"uploaded","browser_download_url":"migration"},
          {"name":"AudiolyTV.apk","state":"uploaded","browser_download_url":"tv"},
          {"name":"Audioly.apk","state":"uploaded","browser_download_url":"https://github.com/audioly-music/Audioly/releases/download/v2.2.0/Audioly.apk","digest":"sha256:${"a".repeat(64)}","size":12345}
        ]}""").jsonObject
        val selected = AppUpdateChecker.selectProductionApk(canonical)
        assertEquals("Audioly.apk", selected?.name)
        assertEquals("a".repeat(64), selected?.sha256)
        assertEquals(12345L, selected?.size)
    }

    private val release = Json.parseToJsonElement(
        """
        {"assets":[
          {"name":"Audioly-v1.9.1.apk","browser_download_url":"https://x/universal","state":"uploaded","digest":"sha256:${"a".repeat(64)}","size":100},
          {"name":"Audioly-v1.9.1_arm64-v8a.apk","browser_download_url":"https://x/arm64","state":"uploaded","digest":"sha256:${"b".repeat(64)}","size":70},
          {"name":"Audioly-v1.9.1_armeabi-v7a.apk","browser_download_url":"https://x/arm","state":"uploaded","digest":"sha256:${"c".repeat(64)}","size":60},
          {"name":"AudiolyTV-v1.9.1.apk","browser_download_url":"https://x/tv","state":"uploaded","digest":"sha256:${"d".repeat(64)}","size":90}
        ]}
        """.trimIndent(),
    ).jsonObject

    @Test
    fun `the device ABI split wins over the universal APK`() {
        val asset = AppUpdateChecker.selectUpdateApk(release, listOf("arm64-v8a", "armeabi-v7a"), "Audioly-")
        assertEquals("Audioly-v1.9.1_arm64-v8a.apk", asset?.name)
        assertEquals("https://x/arm64", asset?.url)
        assertEquals("b".repeat(64), asset?.sha256)
        assertEquals(70L, asset?.size)
    }

    @Test
    fun `the universal APK is the fallback when no ABI matches`() {
        val asset = AppUpdateChecker.selectUpdateApk(release, listOf("x86_64"), "Audioly-")
        assertEquals("Audioly-v1.9.1.apk", asset?.name)
    }

    @Test
    fun `the TV APK is never selected by the phone prefix`() {
        val asset = AppUpdateChecker.selectUpdateApk(release, listOf("arm64-v8a"), "Audioly-")
        assertEquals("Audioly-v1.9.1_arm64-v8a.apk", asset?.name)
        assertNull(AppUpdateChecker.selectUpdateApk(release, emptyList(), "NoSuchPrefix-"))
    }

    @Test
    fun `a different or unreadable package is refused, never thrown`() {
        assertEquals(true, AppUpdateChecker.isExpectedPackage("com.music.audioly", "com.music.audioly"))
        // A dev build offered the release APK.
        assertEquals(false, AppUpdateChecker.isExpectedPackage("com.music.audioly", "com.dev.audioly"))
        assertEquals(false, AppUpdateChecker.isExpectedPackage(null, "com.music.audioly"))
    }
}
