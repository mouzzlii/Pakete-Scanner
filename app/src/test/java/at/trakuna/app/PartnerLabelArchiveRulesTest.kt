package at.trakuna.app

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class PartnerLabelArchiveRulesTest {
    @get:Rule val temporary = TemporaryFolder()
    private val digest = "a".repeat(64)
    private fun parcel(id: String, code: String = "SYNTHETIC-$id", carrier: String = "GLS") =
        ParcelEntry(id, code, carrier)
    private fun label(id: String = "label-1", pages: Int = 1, sha: String? = digest) = PartnerLabelRecord(
        id = id,
        fileName = "partner-label-$id.pdf",
        displayName = "Herstelleretikett (Original-PDF)",
        pageCount = pages,
        importedAt = 1234L,
        contentSha256 = sha
    )
    private fun bind(record: PartnerLabelRecord, vararg parcels: ParcelEntry) =
        PartnerLabelArchiveRules.bindPages(listOf(record), record.id, parcels.toList(), digest).single()

    @Test fun newOriginalIsArchivedUnassigned() {
        val record = label(pages = 2)
        PartnerLabelArchiveRules.validateRecords(listOf(record))
        assertEquals(emptyList<String>(), record.pageParcelIds)
        assertFalse(PartnerLabelArchiveRules.readyToPrint(record, emptyList()))
    }

    @Test fun everyPageNeedsAnExplicitUniqueParcelMapping() {
        val original = label(pages = 2)
        val parcels = listOf(parcel("a"), parcel("b"))
        val assigned = bind(original, *parcels.toTypedArray())
        assertEquals(listOf("a", "b"), assigned.pageParcelIds)
        assertEquals(parcels.map { PartnerLabelParcelIdentity.from(it) }, assigned.pageParcelIdentities)
        assertTrue(PartnerLabelArchiveRules.readyToPrint(assigned, parcels))
        assertFalse(PartnerLabelArchiveRules.readyToPrint(assigned, parcels.reversed()))
    }

    @Test fun pageCountAloneNeverCreatesAnAssignment() {
        val original = label(pages = 2)
        assertThrows(IllegalArgumentException::class.java) { bind(original, parcel("a")) }
    }

    @Test fun rejectsDuplicateParcelAcrossPagesOrLabels() {
        val original = label(pages = 2)
        assertThrows(IllegalArgumentException::class.java) { bind(original, parcel("a"), parcel("a")) }
        val assigned = bind(original, parcel("a"), parcel("b"))
        val second = label("label-2")
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.bindPages(listOf(assigned, second), second.id, listOf(parcel("a")), digest)
        }
    }

    @Test fun explicitMappingCanBeCorrectedWithoutChangingTheOriginalFile() {
        val original = label()
        val first = bind(original, parcel("a"))
        val corrected = bind(first, parcel("b"))
        PartnerLabelArchiveRules.validateUpdate(listOf(first), listOf(corrected), listOf(parcel("b")))
        assertEquals("partner-label-label-1.pdf", corrected.fileName)
        assertEquals(digest, corrected.contentSha256)
        assertEquals(listOf("b"), corrected.pageParcelIds)
    }

    @Test fun archiveIsAppendOnlyAndDoesNotAllowUnmappingToEmpty() {
        val first = label()
        val second = label("label-2")
        PartnerLabelArchiveRules.validateUpdate(listOf(first), listOf(first, second), emptyList())
        val assigned = bind(first, parcel("a"))
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(listOf(assigned), emptyList(), emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(listOf(assigned), listOf(first), listOf(parcel("a")))
        }
    }

    @Test fun normalHandoverSelectionIsIndependentFromLabelMappingCandidates() {
        val original = label(pages = 2)
        val waitingA = parcel("waiting-a")
        val waitingB = parcel("waiting-b")
        val otherCarrier = parcel("dpd", carrier = "DPD")
        val alreadyMapped = parcel("other-label")
        val otherLabel = bind(label("label-2"), alreadyMapped)
        val records = listOf(original, otherLabel)
        val all = listOf(waitingA, waitingB, otherCarrier, alreadyMapped)
        // The handover selection may be empty; archive mapping receives the current parcel list.
        assertEquals(listOf(waitingA, waitingB, otherCarrier),
            PartnerLabelArchiveRules.eligibleParcels(records, original.id, all, emptyList(), null))
        assertEquals(listOf(waitingB),
            PartnerLabelArchiveRules.eligibleParcels(records, original.id, all, listOf(waitingA.id), null))
        assertEquals(listOf(waitingA, waitingB, otherCarrier),
            PartnerLabelArchiveRules.eligibleParcels(records, original.id, all, listOf(waitingA.id), waitingA.id))
        val bound = PartnerLabelArchiveRules.bindPages(records, original.id, listOf(waitingA, waitingB), digest).first()
        assertTrue(PartnerLabelArchiveRules.readyToPrint(bound, listOf(waitingA, waitingB)))
        assertTrue(PartnerLabelArchiveRules.readyToPrint(bound, listOf(waitingA, waitingB))) // repeat handoff
    }

    @Test fun cannotBindDifferentCarriersOrAnExcludedHistoricalCarrier() {
        val original = label(pages = 2)
        assertThrows(IllegalArgumentException::class.java) {
            bind(original, parcel("a"), parcel("b", carrier = "DPD"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            bind(label(), parcel("legacy", carrier = "Österreichische Post"))
        }
    }

    @Test fun changedTrackingOrCarrierOrMissingParcelBlocksOldLabelWithoutDeletingArchive() {
        val a = parcel("a")
        val mapped = bind(label(), a)
        assertFalse(PartnerLabelArchiveRules.readyToPrint(mapped, listOf(a.copy(code = "WRONG-CODE"))))
        assertFalse(PartnerLabelArchiveRules.readyToPrint(mapped, listOf(a.copy(carrier = "DPD"))))
        assertFalse(PartnerLabelArchiveRules.readyToPrint(mapped, emptyList()))
        // Keeping an old stale record or adding another unassigned original must not lock the entire vault.
        PartnerLabelArchiveRules.validateUpdate(listOf(mapped), listOf(mapped, label("next")), emptyList())
    }

    @Test fun vaultRejectsMappingToMissingOrEditedParcelAndForgedSnapshot() {
        val original = label()
        val a = parcel("a")
        val mapped = bind(original, a)
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(listOf(original), listOf(mapped), emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(listOf(original), listOf(mapped), listOf(a.copy(code = "STALE")))
        }
        val forged = mapped.copy(pageParcelIdentities = listOf(PartnerLabelParcelIdentity("not-a", a.code, a.carrier)))
        assertThrows(IllegalArgumentException::class.java) { PartnerLabelArchiveRules.validateRecord(forged) }
    }

    @Test fun legacyMappingIsRetainedButRequiresExplicitRecheckAndCannotChangeKnownHash() {
        val old = label(sha = null).copy(pageParcelIds = listOf("a"))
        val a = parcel("a")
        PartnerLabelArchiveRules.validateRecords(listOf(old))
        assertFalse(PartnerLabelArchiveRules.readyToPrint(old, listOf(a)))
        val checked = bind(old, a)
        PartnerLabelArchiveRules.validateUpdate(listOf(old), listOf(checked), listOf(a))
        assertTrue(PartnerLabelArchiveRules.readyToPrint(checked, listOf(a)))
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.bindPages(listOf(checked), checked.id, listOf(a), "b".repeat(64))
        }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelArchiveRules.validateUpdate(listOf(checked), listOf(checked.copy(contentSha256 = "b".repeat(64))), listOf(a))
        }
    }

    @Test fun originalPdfFingerprintRejectsSameSizeSubstitutionAndMissingFile() {
        val original = syntheticPdf("SYNTHETIC-A")
        val substituted = syntheticPdf("SYNTHETIC-B")
        assertEquals(original.size, substituted.size)
        val file = temporary.newFile("partner-label-test.pdf")
        file.writeBytes(original)
        val sha = PartnerLabelPdfIntegrity.digest(original)
        assertArrayEquals(original, PartnerLabelPdfIntegrity.readVerified(file, sha))
        assertArrayEquals(original, PartnerLabelPdfIntegrity.readVerified(file, sha))
        file.writeBytes(substituted)
        assertThrows(IllegalArgumentException::class.java) { PartnerLabelPdfIntegrity.readVerified(file, sha) }
        file.writeText("fake")
        assertThrows(IllegalArgumentException::class.java) { PartnerLabelPdfIntegrity.readVerified(file) }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerLabelPdfIntegrity.readVerified(java.io.File(temporary.root, "absent.pdf"), sha)
        }
    }

    @Test fun oversizedPdfIsRejectedBeforeLoading() {
        val file = temporary.newFile("oversized.pdf")
        java.io.RandomAccessFile(file, "rw").use { it.setLength(PartnerLabelPdfIntegrity.MAX_BYTES.toLong() + 1) }
        assertThrows(IllegalArgumentException::class.java) { PartnerLabelPdfIntegrity.readVerified(file) }
    }

    @Test fun printRangeMustExplicitlyCoverWholeOriginal() {
        assertTrue(PartnerLabelArchiveRules.fullDocumentRequested(listOf(0..Int.MAX_VALUE), 3))
        assertTrue(PartnerLabelArchiveRules.fullDocumentRequested(listOf(0..1, 2..2), 3))
        assertTrue(PartnerLabelArchiveRules.fullDocumentRequested(listOf(0..0), 1))
        assertFalse(PartnerLabelArchiveRules.fullDocumentRequested(listOf(1..1), 3))
        assertFalse(PartnerLabelArchiveRules.fullDocumentRequested(listOf(0..0, 2..2), 3))
        assertFalse(PartnerLabelArchiveRules.fullDocumentRequested(listOf(0..3), 3))
        assertFalse(PartnerLabelArchiveRules.fullDocumentRequested(emptyList(), 3))
        assertFalse(PartnerLabelArchiveRules.fullDocumentRequested(null, 3))
    }

    /** Tiny structurally valid original PDF fixture with a visible synthetic parcel code, no real shipment data. */
    private fun syntheticPdf(code: String): ByteArray {
        val stream = "BT /F1 14 Tf 10 60 Td (" + code + ") Tj ET\n"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 220 100] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Length " + stream.length + " >>\nstream\n" + stream + "endstream"
        )
        val body = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEachIndexed { index, obj ->
            offsets.add(body.length)
            body.append(index + 1).append(" 0 obj\n").append(obj).append("\nendobj\n")
        }
        val xref = body.length
        body.append("xref\n0 6\n0000000000 65535 f \n")
        offsets.forEach { body.append("%010d 00000 n \n".format(java.util.Locale.ROOT, it)) }
        body.append("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n")
        return body.toString().toByteArray(Charsets.US_ASCII)
    }
}
