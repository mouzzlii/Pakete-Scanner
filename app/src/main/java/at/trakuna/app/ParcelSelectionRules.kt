package at.trakuna.app

/**
 * Toggles only the candidate IDs supplied by the current visible/group scope.
 * IDs outside that scope are preserved, so filtering never selects hidden rows.
 */
object ParcelSelectionRules {
    fun toggle(selectedIds: Set<String>, candidateIds: Set<String>): Set<String> {
        if (candidateIds.isEmpty()) return selectedIds
        return if (candidateIds.all { it in selectedIds }) {
            selectedIds - candidateIds
        } else {
            selectedIds + candidateIds
        }
    }
}
