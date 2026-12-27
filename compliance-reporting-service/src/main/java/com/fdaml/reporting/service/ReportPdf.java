package com.fdaml.reporting.service;

import com.fdaml.common.error.ApiException;
import com.fdaml.common.error.ErrorCode;
import com.fdaml.reporting.entity.ComplianceReport;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

@Component
public class ReportPdf {
    private static final float FONT_SIZE = 10;
    private static final float MARGIN = 50;
    private static final float LINE_HEIGHT = 14;
    private static final int LINES_PER_PAGE = 52;

    public byte[] render(ComplianceReport report) throws IOException {
        try (PDDocument document = new PDDocument();
             InputStream fontData = ReportPdf.class.getResourceAsStream("/NotoSans-Regular.ttf");
             ByteArrayOutputStream result = new ByteArrayOutputStream()) {
            if (fontData == null) {
                throw new IOException("Report PDF font is missing");
            }
            PDType0Font font = PDType0Font.load(document, fontData);
            List<String> lines = new ArrayList<>();
            add(lines, font, "Compliance report");
            add(lines, font, "Report ID: " + report.getReportId());
            add(lines, font, "Type: " + report.getType());
            add(lines, font, "Case ID: " + value(report.getCaseId()));
            add(lines, font, "Title: " + report.getTitle());
            add(lines, font, "Status: " + report.getStatus());
            add(lines, font, "Prepared by: " + value(report.getPreparedBy()));
            add(lines, font, "Approved by: " + value(report.getApprovedBy()));
            add(lines, font, "Submission reference: " + value(report.getSubmissionReference()));
            add(lines, font, "Acknowledgement reference: " + value(report.getAcknowledgementReference()));
            add(lines, font, "Narrative:");
            add(lines, font, report.getNarrative());
            for (int start = 0; start < lines.size(); start += LINES_PER_PAGE) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, FONT_SIZE);
                    content.setLeading(LINE_HEIGHT);
                    content.newLineAtOffset(MARGIN, PDRectangle.A4.getHeight() - MARGIN);
                    for (int i = start; i < Math.min(start + LINES_PER_PAGE, lines.size()); i++) {
                        content.showText(lines.get(i));
                        content.newLine();
                    }
                    content.endText();
                }
            }
            document.save(result);
            return result.toByteArray();
        }
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }

    private static void add(List<String> lines, PDType0Font font, String text) throws IOException {
        float maxWidth = PDRectangle.A4.getWidth() - 2 * MARGIN;
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        for (String paragraph : normalized.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            float width = 0;
            for (int offset = 0; offset < paragraph.length();) {
                int codePoint = paragraph.codePointAt(offset);
                String character = new String(Character.toChars(codePoint));
                float characterWidth;
                try {
                    characterWidth = font.getStringWidth(character) * FONT_SIZE / 1000;
                } catch (IllegalArgumentException ex) {
                    throw new ApiException(ErrorCode.VALIDATION_FAILED,
                            "PDF export cannot represent character U+" + Integer.toHexString(codePoint).toUpperCase()
                                    + "; use CSV export instead");
                }
                if (width + characterWidth > maxWidth && !line.isEmpty()) {
                    lines.add(line.toString());
                    line.setLength(0);
                    width = 0;
                }
                line.append(character);
                width += characterWidth;
                offset += Character.charCount(codePoint);
            }
            lines.add(line.toString());
        }
    }
}
