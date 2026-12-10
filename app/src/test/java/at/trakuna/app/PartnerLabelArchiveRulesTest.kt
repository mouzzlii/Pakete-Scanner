package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PartnerLabelArchiveRulesTest {
    private fun label(id: String = "label-1", pages: Int = 1) = PartnerLabelRecord(
        id = id,
        fileName = "partner-label-$id.pdf",
        displayName = "Herstelleretikett (Original-PDF)",
        pageCount = pages,
        importedAt = 1234L
    )

    @Test
    fun newOriginalIsArchivedUnassigned() {
        val record = label(pages = 2)
        PartnerLabelArchiveRules.validateRecords(listOf(record))
        assertEquals(emptyList<String>(), record.pageParcelIds)
    }

    @Test
    fun everyPageNeedsAnExplicitUniqueParcelMapping() {
        val original = label(pages = 2)
        val assigned = PartnerLabelArchiveRules.assignPages(
            listOf(original), original.id, listOf("parcel-a", "parcel-b")
        )
        assertEquals(listOf("parcel-a", "parcel-b"), assigned.single().pageParcelIds)
    }

    @Test
    fun pageCountAloneNeverCreatesAnAssignment() {
        val original = label(pages = 2)
        assertEquals(emptyList<String>(), original.pageParcelIds)
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.assignPages(listOf(original), original.id, listOf("parcel-a"))
        }
    }

    @Test
    fun rejectsDuplicateParcelAcrossPagesOrLabels() {
        val original = label(pages = 2)
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.assignPages(listOf(original), original.id, listOf("parcel-a", "parcel-a"))
        }
        val assigned = original.copy(pageParcelIds = listOf("parcel-a"))
        val second = label("label-2")
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.assignPages(listOf(assigned, second), second.id, listOf("parcel-a"))
        }
    }

    @Test
    fun explicitMappingCanBeCorrectedWithoutChangingTheOriginalFile() {
        val original = label()
        val first = PartnerLabelArchiveRules.assignPages(listOf(original), original.id, listOf("parcel-a"))
        val corrected = PartnerLabelArchiveRules.assignPages(first, original.id, listOf("parcel-b"))
        PartnerLabelArchiveRules.validateUpdate(first, corrected)
        assertEquals("partner-label-label-1.pdf", corrected.single().fileName)
        assertEquals(listOf("parcel-b"), corrected.single().pageParcelIds)
    }

    @Test
    fun archiveIsAppendOnlyAndAssignedMappingsAreImmutable() {
        val first = label()
        val second = label("label-2")
        PartnerLabelArchiveRules.validateUpdate(listOf(first), listOf(first, second))
        val assigned = PartnerLabelArchiveRules.assignPages(listOf(first), first.id, listOf("parcel-a"))
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(assigned, emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(assigned, listOf(first))
        }
    }
}
