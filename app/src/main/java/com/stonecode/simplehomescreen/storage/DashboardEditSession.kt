package com.stonecode.simplehomescreen.storage

internal sealed interface DashboardEdit {
    data class MoveToPage(val page: Int) : DashboardEdit
    data class Move(val position: GridPosition) : DashboardEdit
    data class Resize(val span: GridSpan) : DashboardEdit
}

/** Holds validated, unsaved edits until Done. Dropping the session is Cancel. */
internal class DashboardEditSession(
    private val editor: DashboardWorkspace,
    private val original: List<DashboardItem>,
) {
    private var draft = original

    fun visibleItems(): List<DashboardItem> = editor.displayItems(draft).first

    fun preview(id: String, edit: DashboardEdit): DashboardChange = editor.edit(draft, id, edit)

    fun stage(id: String, edit: DashboardEdit): Boolean {
        val result = preview(id, edit) as? DashboardChange.Success ?: return false
        draft = result.items
        return true
    }

    fun arrange(page: Int, order: List<String>): Boolean {
        val result = editor.arrange(draft, page, order) as? DashboardChange.Success ?: return false
        draft = result.items
        return true
    }

    fun remove(id: String): Boolean {
        val result = editor.remove(draft, id) as? DashboardChange.Success ?: return false
        draft = result.items
        return true
    }

    fun commit(current: List<DashboardItem>, save: (List<DashboardItem>) -> Boolean): Boolean =
        current == original && (draft == original || save(draft))
}
