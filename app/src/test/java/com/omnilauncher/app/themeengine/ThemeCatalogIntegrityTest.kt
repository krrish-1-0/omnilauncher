package com.omnilauncher.app.themeengine

import com.omnilauncher.app.core.launcher.BuiltInIconPack
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeCatalogIntegrityTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun bundledThemeCatalogHas100UniqueThemesWithExistingWallpapers() {
        val assetsDir = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { it.exists() }
        assertNotNull("Could not locate assets directory", assetsDir)

        val catalogFile = File(assetsDir!!, "theme_catalog.json")
        assertTrue("theme_catalog.json must exist", catalogFile.exists())

        val themes = json.decodeFromString<List<ThemePackConfig>>(catalogFile.readText())
        assertEquals("Expected exactly 100 unique bundled themes", 100, themes.size)

        val ids = themes.map { it.themeId }.toSet()
        assertEquals("All 100 themes must have unique themeIds", 100, ids.size)

        val wallpapersDir = File(assetsDir, "wallpapers")
        assertTrue("wallpapers directory must exist", wallpapersDir.exists())

        val referencedWallpapers = mutableSetOf<String>()
        for (theme in themes) {
            assertTrue("Theme ${theme.themeId} must have a non-blank name", theme.name.isNotBlank())
            val wp = theme.backgroundEffect.wallpaper
            assertTrue("Theme ${theme.themeId} must specify a wallpaper file", wp.isNotBlank())
            val wpFile = File(wallpapersDir, wp)
            assertTrue("Wallpaper $wp for theme ${theme.themeId} must exist", wpFile.exists() && wpFile.length() > 1024)
            referencedWallpapers.add(wp)
        }

        // Verify reference flagship mineral themes are present
        assertTrue("travertine_terraces" in ids)
        assertTrue("misty_canyon" in ids)
        assertTrue("sand_ridge" in ids)
        assertTrue("slate_water" in ids)
    }

    @Test
    fun mineralIconPackAndChamferShapeAreRegistered() {
        assertNotNull(BuiltInIconPack.fromId("BUILTIN_OMNI_MINERAL"))
        assertTrue(IconShapeMask.CHAMFER in IconShapeMask.ALL)
        assertEquals(IconShapeMask.ChamferShape, resolveIconShapeMask("CHAMFER"))
    }
}
