package com.bookingmanager.bookingmanager.util;

import com.bookingmanager.bookingmanager.model.Event;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ReceiptExporter {

    public static File exportInvoice(Event event) throws IOException, DocumentException {
        File invoiceFolder = new File("invoices");
        if (!invoiceFolder.exists()) {
            invoiceFolder.mkdir();
        }

        String clientName = "Client";
        if (event.getClientName() != null && !event.getClientName().isBlank()) {
            clientName = event.getClientName().trim();
        }

        String safeClientName = clientName.replaceAll("\\s+", "_");
        String filePath = "invoices/ClientHub_Invoice_" + event.getBookingId() + "_" + safeClientName + ".pdf";
        File invoiceFile = new File(filePath);

        Document document = new Document(PageSize.A4, 45, 45, 50, 50);
        PdfWriter.getInstance(document, new FileOutputStream(invoiceFile));
        document.open();

        Font brandFont = new Font(Font.HELVETICA, 22, Font.BOLD, new Color(109, 40, 217));
        Font subTitleFont = new Font(Font.HELVETICA, 11, Font.NORMAL, Color.GRAY);
        Font sectionFont = new Font(Font.HELVETICA, 13, Font.BOLD, new Color(30, 41, 59));
        Font labelFont = new Font(Font.HELVETICA, 11, Font.BOLD, new Color(51, 65, 85));
        Font valueFont = new Font(Font.HELVETICA, 11, Font.NORMAL, Color.BLACK);
        Font totalFont = new Font(Font.HELVETICA, 12, Font.BOLD, new Color(16, 185, 129));

        Paragraph brandParagraph = new Paragraph("CLIENTHUB", brandFont);
        brandParagraph.setAlignment(Element.ALIGN_LEFT);
        document.add(brandParagraph);

        Paragraph subTitleParagraph = new Paragraph("Official Client Booking & Service Invoice", subTitleFont);
        subTitleParagraph.setSpacingAfter(20);
        document.add(subTitleParagraph);

        String currentDateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        Paragraph metaParagraph = new Paragraph(
                "Invoice ID: #INV-" + event.getBookingId() + "   |   Generated: " + currentDateTime,
                valueFont
        );
        metaParagraph.setSpacingAfter(18);
        document.add(metaParagraph);

        Paragraph detailsHeading = new Paragraph("Client & Booking Details", sectionFont);
        detailsHeading.setSpacingAfter(8);
        document.add(detailsHeading);

        PdfPTable detailsTable = new PdfPTable(2);
        detailsTable.setWidthPercentage(100);
        detailsTable.setWidths(new float[]{35f, 65f});
        detailsTable.setSpacingAfter(20);

        addRow(detailsTable, "Client Name:", clientName, labelFont, valueFont);
        addRow(detailsTable, "Contact Info:", event.getPhone(), labelFont, valueFont);
        addRow(detailsTable, "Service:", event.getEventType(), labelFont, valueFont);
        addRow(detailsTable, "Deadline / Date:", event.getEventDate(), labelFont, valueFont);
        addRow(detailsTable, "Notes:", event.getVenue(), labelFont, valueFont);
        addRow(detailsTable, "Package / Details:", event.getPackageNote(), labelFont, valueFont);
        addRow(detailsTable, "Milestone:", event.getDeliveryStatus(), labelFont, valueFont);

        document.add(detailsTable);

        Paragraph paymentHeading = new Paragraph("Payment Summary", sectionFont);
        paymentHeading.setSpacingAfter(8);
        document.add(paymentHeading);

        PdfPTable paymentTable = new PdfPTable(2);
        paymentTable.setWidthPercentage(100);
        paymentTable.setWidths(new float[]{60f, 40f});
        paymentTable.setSpacingAfter(25);

        addRow(paymentTable, "Total Service Charge:", String.format("%.2f BDT", event.getTotalAmount()), labelFont, valueFont);
        addRow(paymentTable, "Paid / Advance Amount:", String.format("%.2f BDT", event.getPaidAmount()), labelFont, valueFont);
        addRow(paymentTable, "Remaining Due Amount:", String.format("%.2f BDT", event.getDueAmount()), labelFont, valueFont);

        String paymentStatusText = "PENDING";
        if (event.getPaymentStatus() != null) {
            paymentStatusText = event.getPaymentStatus().toUpperCase();
        }
        addRow(paymentTable, "Payment Status:", paymentStatusText, labelFont, totalFont);

        document.add(paymentTable);

        Paragraph footerParagraph = new Paragraph(
                "Thank you for choosing ClientHub! Please keep this invoice for future reference.",
                subTitleFont
        );
        footerParagraph.setAlignment(Element.ALIGN_CENTER);
        footerParagraph.setSpacingBefore(30);
        document.add(footerParagraph);

        document.close();
        return invoiceFile;
    }

    private static void addRow(PdfPTable table, String key, String value, Font keyFont, Font valFont) {
        PdfPCell cellKey = new PdfPCell(new Phrase(key, keyFont));
        cellKey.setPadding(8);
        cellKey.setBackgroundColor(new Color(241, 245, 249));
        cellKey.setBorderColor(new Color(226, 232, 240));

        String displayValue = "N/A";
        if (value != null && !value.isBlank()) {
            displayValue = value;
        }

        PdfPCell cellVal = new PdfPCell(new Phrase(displayValue, valFont));
        cellVal.setPadding(8);
        cellVal.setBorderColor(new Color(226, 232, 240));

        table.addCell(cellKey);
        table.addCell(cellVal);
    }
}