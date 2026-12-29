package com.omnilauncher.app.core.launcher

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppIconStudioCatalogTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun iconCatalog_contains30PrimaryAnd30SocialIconsWithExistingAssets() {
        val assetsRoot = sequenceOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { File(it, "app_icon_studio/icon_catalog.json").exists() }
            ?: error("Could not locate app_icon_studio/icon_catalog.json")

        val catalogFile = File(assetsRoot, "app_icon_studio/icon_catalog.json")
        val payload = json.decodeFromString<StudioIconCatalogPayload>(catalogFile.readText())

        assertEquals(30, payload.icons.size)
        assertEquals(30, payload.socialBonusIcons.size)
        assertEquals(30, payload.icons.map { it.id }.toSet().size)
        assertTrue(payload.packageMappings.size >= 60)

        payload.icons.forEach { entry ->
            assertTrue("Missing icon asset: ${entry.assetPath}", File(assetsRoot, entry.assetPath).exists())
            assertTrue("Missing monochrome asset: ${entry.monochromePath}", File(assetsRoot, entry.monochromePath).exists())
        }
        payload.socialBonusIcons.forEach { entry ->
            assertTrue("Missing social asset: ${entry.assetPath}", File(assetsRoot, entry.assetPath).exists())
        }
    }
}
