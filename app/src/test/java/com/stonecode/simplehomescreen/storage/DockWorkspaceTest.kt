package com.stonecode.simplehomescreen.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockWorkspaceTest {
    private val codec = WorkspaceJsonCodec()

    @Test
    fun dockAppsRoundTripWithOrderAndIdentity() {
        val workspace = Workspace(
            dockApps = listOf(
                DockShortcut("dock:com.example.messages/.Main@0", StoredAppId("com.example.messages/.Main", 0), 0),
                DockShortcut("dock:com.example.camera@10", StoredAppId("com.example.camera", 10), 1),
            ),
        )

        val encoded = codec.encode(workspace)
        val decoded = codec.decode(encoded) as WorkspaceJsonCodec.DecodeResult.Current

        assertEquals(workspace, decoded.workspace)
    }

    @Test
    fun workspaceWithoutDockFieldDecodesAsEmptyDock() {
        val legacyV1 = """
            {"schemaVersion":1,"dashboardItems":[],"categoryOverrides":[],
             "categoryWidgets":[],"dashboardPageNames":[],"customCategories":[]}
        """.trimIndent()

        val decoded = codec.decode(legacyV1) as WorkspaceJsonCodec.DecodeResult.Current

        assertEquals(emptyList<DockShortcut>(), decoded.workspace.dockApps)
        assertEquals(Workspace.CURRENT_SCHEMA_VERSION, decoded.workspace.schemaVersion)
    }

    @Test
    fun duplicateDockIdsAreRejected() {
        val duplicate = """
            {"schemaVersion":2,"dashboardItems":[],"categoryOverrides":[],"categoryWidgets":[],
             "dashboardPageNames":[],"customCategories":[],
             "dockApps":[{"id":"dock:a","componentName":"a","userSerial":0,"order":0},
                         {"id":"dock:a","componentName":"b","userSerial":0,"order":1}]}
        """.trimIndent()

        val decoded = codec.decode(duplicate)

        assertTrue(decoded is WorkspaceJsonCodec.DecodeResult.Invalid)
    }

    @Test
    fun schemaZeroIsStillMigratedAsLegacyV0() {
        val legacy = """{"widgets":[{"id":3,"provider":"com.clock/.P"}]}"""

        val decoded = codec.decode(legacy)

        assertTrue(decoded is WorkspaceJsonCodec.DecodeResult.LegacyV0)
    }
}