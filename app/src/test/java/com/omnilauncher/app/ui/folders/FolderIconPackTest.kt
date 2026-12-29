package com.omnilauncher.app.ui.folders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class FolderIconPackTest {

    @Test
    fun folderIconPackHas30UniqueFolderPresetsAnd6Styles() {
        assertEquals(30, FolderIconPreset.entries.size)
        assertEquals(30, FolderIconPreset.entries.map { it.displayName }.toSet().size)
        assertEquals(6, FolderIconStyle.entries.size)
        assertNotNull(FolderIconPreset.fromName("BOOKS"))
        assertNotNull(FolderIconPreset.fromName("MOVIES"))
        assertNotNull(FolderIconPreset.fromName("MAPS"))
        assertNotNull(FolderIconPreset.fromName("CHAT"))
        assertNotNull(FolderIconPreset.fromName("FITNESS"))
        assertNotNull(FolderIconPreset.fromName("NEWS"))
        assertEquals(FolderIconStyle.FROSTED_PAPER, FolderIconStyle.fromName("FROSTED_PAPER"))
        assertEquals(FolderIconStyle.WIREFRAME, FolderIconStyle.fromName("WIREFRAME"))
    }
}
