package com.stonecode.simplehomescreen.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchTest {
    private fun search(vararg apps: String, uses: Map<String, Int> = emptyMap()) =
        AppSearch(apps.toList(), label = { it }, uses = { uses[it] ?: 0 })

    @Test
    fun exactNamesComeFirstThenWordStartsThenInitialsThenAnythingThatContainsIt() {
        val apps = search("Snapmap", "Google Maps", "My Awesome Phone", "Maps & Transit", "Map", "Camera")

        assertEquals(
            listOf("Map", "Maps & Transit", "Google Maps", "My Awesome Phone", "Snapmap"),
            apps.find("map"),
        )
    }

    @Test
    fun theMostOpenedAppWinsAmongEquallyGoodMatches() {
        val apps = search("Calculator", "Calendar", "Camera", "Google Calendar", uses = mapOf("Calendar" to 9, "Camera" to 30))

        assertEquals(listOf("Camera", "Calendar", "Calculator", "Google Calendar"), apps.find("ca"))
        assertEquals(listOf("Calendar", "Calculator", "Google Calendar"), apps.find("cal"))
    }

    @Test
    fun initialsFindNamesOfSeveralWords() {
        assertEquals(listOf("Gmail", "Google Maps"), search("Google Maps", "Gmail", "Images").find("gm"))
    }

    @Test
    fun wordsCanBeTypedInAnyOrderAndOnlyInPart() {
        assertEquals(listOf("Google Maps"), search("Google Maps", "Google Play", "Snapmap").find("map goo"))
    }

    @Test
    fun runTogetherNamesAreSearchedWordByWord() {
        assertEquals(listOf("YouTube"), search("YouTube", "Clock").find("t"))
        assertEquals(listOf("YouTube"), search("YouTube", "Clock").find("you tube"))
        assertEquals(listOf("Google Maps"), search("Google Maps").find("googlemaps"))
    }

    @Test
    fun oneLetterOnlyMatchesTheStartOfAWord() {
        assertEquals(listOf("Maps", "Play Music"), search("Camera", "Play Music", "Maps").find("m"))
    }

    @Test
    fun caseAccentsAndPunctuationDoNotMatter() {
        val apps = search("Pokémon GO", "Disney+", "AT&T")

        assertEquals(listOf("Pokémon GO"), apps.find("POKEMON"))
        assertEquals(listOf("Pokémon GO"), apps.find("pokémon"))
        assertEquals(listOf("Disney+"), apps.find(" disney+ "))
        assertEquals(listOf("AT&T"), apps.find("att"))
    }

    @Test
    fun typosAreForgivenOnlyWhenNothingElseMatches() {
        val apps = search("Spotify", "Calendar", "Google Calendar", "Notes")

        assertEquals("a missing letter", listOf("Spotify"), apps.find("spotfy"))
        assertEquals("two swapped letters", listOf("Notes"), apps.find("ntoes"))
        assertEquals("while still typing", listOf("Spotify"), apps.find("sptoi"))
        assertEquals("in a later word too", listOf("Calendar", "Google Calendar"), apps.find("calandar"))
        // "note" matches, so a near miss such as "Vote" stays out.
        assertEquals(listOf("Notes"), search("Vote", "Notes").find("note"))
    }

    @Test
    fun shortOrUnrelatedTextFindsNothing() {
        val apps = search("Maps", "Notes")

        assertTrue("too short to be a typo", apps.find("mpa").isEmpty())
        assertTrue(apps.find("zzzzzzzz").isEmpty())
        assertTrue(apps.find("").isEmpty())
        assertTrue(apps.find("  - ").isEmpty())
    }
}
