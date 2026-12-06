package com.baschar.videoplayer.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun parsesTagsWithAndWithoutPrefix() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("V1.2.3"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("1.2.3"))
    }

    @Test
    fun parsesMissingComponentsAsZero() {
        assertEquals(AppVersion(2, 0, 0), AppVersion.parse("v2"))
        assertEquals(AppVersion(2, 1, 0), AppVersion.parse("2.1"))
        assertEquals(AppVersion(1, 2, 3, 4), AppVersion.parse("1.2.3.4"))
    }

    @Test
    fun ignoresPreReleaseAndBuildSuffixes() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3-beta.1"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("1.2.3+42"))
    }

    @Test
    fun rejectsInvalidVersionStrings() {
        assertNull(AppVersion.parse(null))
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("latest"))
        assertNull(AppVersion.parse("v1.2.3.4.5"))
        assertNull(AppVersion.parse("1..3"))
        assertNull(AppVersion.parse("1.2.3-"))
    }

    @Test
    fun comparesNumericallyNotLexicographically() {
        assertTrue(AppVersion.parse("1.10.0")!! > AppVersion.parse("1.9.9")!!)
        assertTrue(AppVersion.parse("2.0.0")!! > AppVersion.parse("1.99.99")!!)
        assertTrue(AppVersion.parse("1.0.1")!! > AppVersion.parse("1.0.0")!!)
        assertEquals(0, AppVersion.parse("1.0")!!.compareTo(AppVersion.parse("1.0.0")!!))
    }

    @Test
    fun toStringDropsZeroBuildComponent() {
        assertEquals("1.2.3", AppVersion(1, 2, 3).toString())
        assertEquals("1.2.3.4", AppVersion(1, 2, 3, 4).toString())
    }
}
