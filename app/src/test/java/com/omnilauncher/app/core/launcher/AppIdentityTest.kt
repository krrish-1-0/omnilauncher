package com.omnilauncher.app.core.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIdentityTest {

    @Test
    fun primaryProfileKey_preservesLegacyFormat() {
        val key = AppIdentity.key(
            packageName = "com.example.chat",
            activityName = "com.example.chat.MainActivity",
            userSerialNumber = 0L,
            isPrimaryProfile = true
        )
        assertEquals("com.example.chat/com.example.chat.MainActivity", key)
        assertFalse(AppIdentity.isSecondaryProfileKey(key))
        assertNull(AppIdentity.extractUserSerial(key))
    }

    @Test
    fun secondaryProfiles_generateDistinctNonCollidingKeys() {
        val personal = AppIdentity.key("com.example.chat", "com.example.chat.MainActivity", 0L, isPrimaryProfile = true)
        val work = AppIdentity.key("com.example.chat", "com.example.chat.MainActivity", 10L, isPrimaryProfile = false)
        val privateSpace = AppIdentity.key("com.example.chat", "com.example.chat.MainActivity", 11L, isPrimaryProfile = false)

        assertNotEquals(personal, work)
        assertNotEquals(personal, privateSpace)
        assertNotEquals(work, privateSpace)

        assertEquals("com.example.chat/com.example.chat.MainActivity#u10", work)
        assertEquals("com.example.chat/com.example.chat.MainActivity#u11", privateSpace)

        assertTrue(AppIdentity.isSecondaryProfileKey(work))
        assertEquals(10L, AppIdentity.extractUserSerial(work))
        assertEquals(personal, AppIdentity.stripProfileSuffix(work))
    }
}
