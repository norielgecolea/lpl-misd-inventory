package org.lpu.nors.codes.asset.recommendation.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.lpu.nors.codes.asset.recommendation.model.Recommendation;
import org.lpu.nors.codes.asset.recommendation.model.RecommendationLine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RecommendationPdfWriter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMMM d, yyyy").withZone(ZoneId.of("Asia/Manila"));

    private final String zone;

    public RecommendationPdfWriter(@Value("${app.zone:Asia/Manila}") String zone) {
        this.zone = zone;
    }

    public byte[] render(Recommendation recommendation) {
        try {
            return renderDocument(recommendation);
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not render the recommendation PDF", ex);
        }
    }

    private byte[] renderDocument(Recommendation recommendation) throws DocumentException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 48, 48, 48, 48);
        PdfWriter.getInstance(document, output);
        document.open();

        Font school = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(153, 27, 27));
        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font label = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        Font body = FontFactory.getFont(FontFactory.HELVETICA, 10);

        Paragraph heading = new Paragraph("Lyceum of the Philippines University", school);
        heading.setAlignment(Element.ALIGN_CENTER);
        document.add(heading);
        Paragraph form = new Paragraph("Asset Recommendation", title);
        form.setAlignment(Element.ALIGN_CENTER);
        form.setSpacingAfter(14);
        document.add(form);

        document.add(line("Recommendation No.", recommendation.getRecommendationNo(), label, body));
        document.add(line("Status", recommendation.getStatus().name(), label, body));
        document.add(line("Department", recommendation.getDepartment().getName(), label, body));
        String employee = recommendation.getPersonnel() == null
                ? "—"
                : recommendation.getPersonnel().getName() + " (" + recommendation.getPersonnel().getEmployeeNo() + ")";
        document.add(line("Recommended accountability", employee, label, body));
        String issued = recommendation.getIssuedAt() == null
                ? "Draft"
                : DATE.withZone(ZoneId.of(zone)).format(recommendation.getIssuedAt());
        document.add(line("Issued", issued, label, body));
        document.add(line("Prepared by", recommendation.getCreatedBy().getUsername(), label, body));

        Paragraph purpose = new Paragraph();
        purpose.setSpacingBefore(8);
        purpose.add(new Phrase("Purpose", label));
        document.add(purpose);
        Paragraph purposeBody = new Paragraph(recommendation.getPurpose(), body);
        purposeBody.setSpacingAfter(12);
        document.add(purposeBody);

        PdfPTable table = new PdfPTable(new float[] {0.6f, 1.4f, 1.4f, 3.2f, 2.4f});
        table.setWidthPercentage(100);
        header(table, "No.", label);
        header(table, "Asset tag", label);
        header(table, "Category", label);
        header(table, "Description", label);
        header(table, "Remarks", label);
        for (RecommendationLine line : recommendation.getLines()) {
            cell(table, Integer.toString(line.getLineNo()), body);
            cell(table, line.getAsset().getAssetTag(), body);
            cell(table, line.getAsset().getCategory().name(), body);
            cell(table, line.getAsset().getDescription(), body);
            cell(table, line.getRemarks() == null ? "" : line.getRemarks(), body);
        }
        document.add(table);

        Paragraph note = new Paragraph(
                "Assigning an asset sets its department to the employee's department. "
                        + "This form recommends the listed assets. Custody changes only when an assignment is recorded.",
                FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, new Color(80, 80, 80))
        );
        note.setSpacingBefore(16);
        document.add(note);

        PdfPTable signatures = new PdfPTable(2);
        signatures.setWidthPercentage(100);
        signatures.setSpacingBefore(36);
        signatures.addCell(signature("Recommended by"));
        signatures.addCell(signature("Noted by"));
        document.add(signatures);

        document.close();
        return output.toByteArray();
    }

    private static Paragraph line(String labelText, String value, Font label, Font body) {
        Paragraph paragraph = new Paragraph();
        paragraph.add(new Phrase(labelText + ": ", label));
        paragraph.add(new Phrase(value == null ? "" : value, body));
        paragraph.setSpacingAfter(3);
        return paragraph;
    }

    private static void header(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new Color(245, 245, 245));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static void cell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static PdfPCell signature(String caption) {
        PdfPCell cell = new PdfPCell(new Phrase(caption + "\n\n\n______________________________"));
        cell.setBorder(0);
        cell.setPaddingTop(8);
        return cell;
    }
}
