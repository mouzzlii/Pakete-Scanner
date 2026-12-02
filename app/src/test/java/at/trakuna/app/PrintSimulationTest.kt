package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PrintSimulationTest {
    private fun validInput() = PrintSimulationInput(
        labelFilePresent = true,
        labelFileNonEmpty = true,
        validPdfSignature = true,
        selectedParcelCount = 1,
        selectedCarrier = "GLS",
        labelCarrier = "GLS",
        exactlyOnePrinterSelected = true,
        printerServiceConfigured = true,
        printerConnectionVerified = true,
        labelPageCount = 1,
        expectedPageCount = 1
    )

    @Test fun testOnlyWithoutLivePrinterEvidenceRemainsUnknown() {
        val report = PrintSimulation.evaluate(
            validInput().copy(
                labelCarrier = null,
                exactlyOnePrinterSelected = false,
                printerServiceConfigured = false,
                printerConnectionVerified = false,
                expectedPageCount = null
            )
        )
        assertEquals(SimulationStatus.UNKNOWN, report.routingStatus)
        assertEquals(SimulationStatus.UNKNOWN, report.labelStatus)
        assertEquals(SimulationStatus.UNKNOWN, report.overallStatus)
        assert(report.details.any { it.contains("kein realer Druck", ignoreCase = true) })
    }

    @Test fun matchingTestDataCanPassWithoutClaimingRealPrint() {
        val report = PrintSimulation.evaluate(validInput())
        assertEquals(SimulationStatus.PASS, report.overallStatus)
        assert(report.details.any { it.contains("kein realer Druck", ignoreCase = true) })
    }

    @Test fun unknownPrinterConnectionCannotBeReportedAsSuccess() {
        val report = PrintSimulation.evaluate(validInput().copy(printerConnectionVerified = false))
        assertEquals(SimulationStatus.UNKNOWN, report.routingStatus)
        assertEquals(SimulationStatus.UNKNOWN, report.overallStatus)
    }

    @Test fun unknownLabelCarrierCannotBeReportedAsCorrectLabel() {
        val report = PrintSimulation.evaluate(validInput().copy(labelCarrier = null))
        assertEquals(SimulationStatus.UNKNOWN, report.labelStatus)
        assertEquals(SimulationStatus.UNKNOWN, report.overallStatus)
    }

    @Test fun wrongCarrierFailsLabelCheck() {
        val report = PrintSimulation.evaluate(validInput().copy(labelCarrier = "DPD"))
        assertEquals(SimulationStatus.FAIL, report.labelStatus)
        assertEquals(SimulationStatus.FAIL, report.overallStatus)
    }

    @Test fun wrongPageCountFailsLabelCheck() {
        val report = PrintSimulation.evaluate(validInput().copy(labelPageCount = 2))
        assertEquals(SimulationStatus.FAIL, report.labelStatus)
        assertEquals(SimulationStatus.FAIL, report.overallStatus)
    }

    @Test fun readablePageCountWithoutKnownProviderLayoutRemainsUnknown() {
        val report = PrintSimulation.evaluate(validInput().copy(expectedPageCount = null))
        assertEquals(SimulationStatus.UNKNOWN, report.labelStatus)
        assertEquals(SimulationStatus.UNKNOWN, report.overallStatus)
        assert(report.details.any { it.contains("Seiten erkannt: 1") })
    }

    @Test fun unreadablePdfPageCountRemainsUnknown() {
        val report = PrintSimulation.evaluate(validInput().copy(labelPageCount = null))
        assertEquals(SimulationStatus.UNKNOWN, report.labelStatus)
        assertEquals(SimulationStatus.UNKNOWN, report.overallStatus)
    }
    @Test fun invalidPdfFailsBeforeAnyPrintHandoff() {
        val report = PrintSimulation.evaluate(validInput().copy(validPdfSignature = false))
        assertEquals(SimulationStatus.FAIL, report.fileStatus)
        assertEquals(SimulationStatus.FAIL, report.overallStatus)
    }
}
