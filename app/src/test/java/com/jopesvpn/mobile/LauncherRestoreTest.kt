package com.jopesvpn.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherRestoreTest {
    @Test
    fun mainActivityAlwaysEnabledAndLegacyAliasesDisabled() {
        val states = LauncherRestore.targetStates("com.jopesvpn.mobile")
        val map = states.associate { it.component to it.enabled }
        assertTrue(map["com.jopesvpn.mobile.MainActivity"] == true)
        assertTrue(map.containsKey("com.jopesvpn.mobile.NotesAlias"))
        assertTrue(map.containsKey("com.jopesvpn.mobile.CalculatorAlias"))
        assertFalse(map["com.jopesvpn.mobile.NotesAlias"]!!)
        assertFalse(map["com.jopesvpn.mobile.CalculatorAlias"]!!)
    }

    @Test
    fun debugSuffixPackageRewritesAliases() {
        val states = LauncherRestore.targetStates("com.jopesvpn.mobile.debug")
        val names = states.map { it.component }
        assertTrue(names.contains("com.jopesvpn.mobile.debug.MainActivity"))
        assertTrue(names.contains("com.jopesvpn.mobile.debug.NotesAlias"))
        assertTrue(names.contains("com.jopesvpn.mobile.debug.CalculatorAlias"))
        assertEquals(3, states.size)
    }
}
