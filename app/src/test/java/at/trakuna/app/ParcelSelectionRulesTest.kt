package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ParcelSelectionRulesTest {
    @Test
    fun selectingVisibleRowsPreservesHiddenSelection() {
        val selected = setOf("hidden-parcel")
        val visible = setOf("visible-one", "visible-two")
        assertEquals(
            setOf("hidden-parcel", "visible-one", "visible-two"),
            ParcelSelectionRules.toggle(selected, visible)
        )
    }

    @Test
    fun deselectingVisibleRowsPreservesOtherGroups() {
        val selected = setOf("other-group", "visible-one", "visible-two")
        val visible = setOf("visible-one", "visible-two")
        assertEquals(
            setOf("other-group"),
            ParcelSelectionRules.toggle(selected, visible)
        )
    }

    @Test
    fun partiallySelectedGroupSelectsEveryCandidate() {
        val selected = setOf("one", "outside")
        val group = setOf("one", "two", "three")
        assertEquals(
            setOf("one", "two", "three", "outside"),
            ParcelSelectionRules.toggle(selected, group)
        )
    }

    @Test
    fun emptyCandidateSetLeavesSelectionUntouched() {
        val selected = setOf("one", "two")
        assertEquals(selected, ParcelSelectionRules.toggle(selected, emptySet()))
    }
}
