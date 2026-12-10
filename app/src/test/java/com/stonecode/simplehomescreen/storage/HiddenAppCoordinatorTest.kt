package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.AppId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replays the hide-or-show decision against a fake workspace store, including one forced to fail
 * its pin removal, so the two-store ordering stays covered without an Android device.
 */
class HiddenAppCoordinatorTest {

    private val mail = AppId("com.google.android.gm/.ConversationActivity", 0)
    private val mailStored = StoredAppId("com.google.android.gm/.ConversationActivity", 0)
    private val key = encodeHiddenAppKey(mailStored)

    private class Fake {
        val hidden = mutableSetOf<String>()
        var pin: DashboardItem? = null
        var pinRemovalSucceeds = true
        var removedPinId: String? = null
        var lastHiddenCall: Pair<StoredAppId, Boolean>? = null

        val coordinator = HiddenAppCoordinator(
            isHidden = { key -> key in hidden },
            setHidden = { id, hide ->
                lastHiddenCall = id to hide
                if (hide) hidden.add(encodeHiddenAppKey(id)) else hidden.remove(encodeHiddenAppKey(id))
            },
            findPin = { pin },
            removePin = { id ->
                removedPinId = id
                pinRemovalSucceeds
            },
        )
    }

    @Test
    fun hidingAddsToHiddenSetAndRemovesExistingPin() {
        val fake = Fake().apply {
            pin = DashboardItem.AppShortcut(
                id = "app:0:com.google.android.gm/.ConversationActivity",
                appId = mailStored,
                position = GridPosition(0, 0, 0),
            )
        }
        val result = fake.coordinator.toggle(mail, key)

        assertEquals(HiddenAppCoordinator.Result.TOGGLED, result)
        assertTrue(key in fake.hidden)
        assertEquals("app:0:com.google.android.gm/.ConversationActivity", fake.removedPinId)
        assertEquals(mailStored to true, fake.lastHiddenCall)
    }

    @Test
    fun showingRemovesFromHiddenSetAndLeavesPinAlone() {
        val fake = Fake().apply {
            hidden.add(key)
            pin = DashboardItem.AppShortcut(
                id = "app:0:com.google.android.gm/.ConversationActivity",
                appId = mailStored,
                position = GridPosition(0, 0, 0),
            )
        }
        val result = fake.coordinator.toggle(mail, key)

        assertEquals(HiddenAppCoordinator.Result.TOGGLED, result)
        assertFalse(key in fake.hidden)
        // Showing must not touch the pin: the app was hidden, so it had no pin to remove anyway.
        assertEquals(null, fake.removedPinId)
        assertEquals(mailStored to false, fake.lastHiddenCall)
    }

    @Test
    fun hidingAnUnpinnedAppSkipsPinRemoval() {
        val fake = Fake().apply { pin = null }
        val result = fake.coordinator.toggle(mail, key)

        assertEquals(HiddenAppCoordinator.Result.TOGGLED, result)
        assertTrue(key in fake.hidden)
        assertEquals(null, fake.removedPinId)
        assertEquals(mailStored to true, fake.lastHiddenCall)
    }

    @Test
    fun failedPinRemovalAbortsBeforeCommittingHide() {
        val fake = Fake().apply {
            pinRemovalSucceeds = false
            pin = DashboardItem.AppShortcut(
                id = "app:0:com.google.android.gm/.ConversationActivity",
                appId = mailStored,
                position = GridPosition(0, 0, 0),
            )
        }
        val result = fake.coordinator.toggle(mail, key)

        assertEquals(HiddenAppCoordinator.Result.PIN_REMOVAL_FAILED, result)
        // The hide flag is never committed when the pin removal fails, so the two stores agree.
        assertFalse(key in fake.hidden)
        assertEquals(null, fake.lastHiddenCall)
    }

    @Test
    fun togglingTwiceReturnsToTheOriginalState() {
        val fake = Fake().apply {
            pin = DashboardItem.AppShortcut(
                id = "app:0:com.google.android.gm/.ConversationActivity",
                appId = mailStored,
                position = GridPosition(0, 0, 0),
            )
        }
        assertEquals(HiddenAppCoordinator.Result.TOGGLED, fake.coordinator.toggle(mail, key))
        assertTrue(key in fake.hidden)
        assertEquals(HiddenAppCoordinator.Result.TOGGLED, fake.coordinator.toggle(mail, key))
        assertFalse(key in fake.hidden)
    }

    @Test
    fun hideKeyIsSharedAcrossActivitiesOfOnePackage() {
        // Two activities of the same package and profile share one hidden key, so hiding one hides
        // the whole package and replaying the toggle through either activity agrees.
        val other = AppId("com.google.android.gm/com.google.android.gm.ComposeActivity", 0)
        assertEquals(key, encodeHiddenAppKey(other.toStoredAppId()))
        val fake = Fake()
        fake.coordinator.toggle(mail, key)
        // Showing via the other activity key (same package) clears the same entry.
        assertEquals(HiddenAppCoordinator.Result.TOGGLED, fake.coordinator.toggle(other, key))
        assertFalse(key in fake.hidden)
    }
}