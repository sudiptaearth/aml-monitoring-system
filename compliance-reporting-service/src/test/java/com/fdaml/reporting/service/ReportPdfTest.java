package com.fdaml.reporting.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fdaml.common.error.ApiException;
import com.fdaml.reporting.entity.ComplianceReport;
import com.fdaml.reporting.entity.ReportStatus;
import com.fdaml.reporting.entity.ReportType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class ReportPdfTest {
    @Test
    void preservesSupportedCharactersAndPaginatesLongNarratives() throws Exception {
        ComplianceReport report = report();
        when(report.getNarrative()).thenReturn(("Review amount: \u20b9100\n").repeat(100) + "End of narrative.");

        try (var document = Loader.loadPDF(new ReportPdf().render(report))) {
            assertThat(document.getNumberOfPages()).isGreaterThan(1);
            assertThat(new PDFTextStripper().getText(document))
                    .contains("Review amount: \u20b9100", "End of narrative.");
        }
    }

    @Test
    void rejectsUnsupportedCharactersInsteadOfDroppingThem() {
        ComplianceReport report = report();
        when(report.getNarrative()).thenReturn("Unsupported \uD83D\uDE00");

        assertThatThrownBy(() -> new ReportPdf().render(report))
                .isInstanceOf(ApiException.class).hasMessageContaining("CSV export");
    }

    private static ComplianceReport report() {
        ComplianceReport report = mock(ComplianceReport.class);
        when(report.getReportId()).thenReturn("RPT-1");
        when(report.getType()).thenReturn(ReportType.MONITORING);
        when(report.getStatus()).thenReturn(ReportStatus.APPROVED);
        when(report.getTitle()).thenReturn("Report");
        return report;
    }
}
