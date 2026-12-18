package org.jsp.LoginAndRegister.Utilities;

import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;

import java.io.*;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

public class CertificateGenerator {

    // Simple in-memory counter (in real case, store in DB)
    private static final AtomicInteger certCounter = new AtomicInteger(1001);

    // ✅ Updated method with "year"
    public static String generateCertificate(String name, String rollNo, String course, String purpose, String year, Long studentId) throws Exception {
        String certNumber = "CERT/2025/" + studentId; // Now based on student ID
        String fileName = name.replaceAll("\\s+", "_") + "_bonafide_certificate.pdf";
        String pdfPath = "certificates/" + fileName;
        String qrPath = "certificates/" + studentId + "_qr.png";
        String logoPath = "src/main/resources/logo.jpeg";

        new File("certificates/").mkdirs();
        String qrContent = "Student Name: " + name + 
                "\nRoll No: " + rollNo + 
                "\nStudent ID: " + studentId + 
                "\nCertificate No: " + certNumber;

BitMatrix matrix = new MultiFormatWriter().encode(qrContent, BarcodeFormat.QR_CODE, 150, 150);
Path qrFilePath = FileSystems.getDefault().getPath(qrPath);
MatrixToImageWriter.writeToPath(matrix, "PNG", qrFilePath);

        // Create PDF
        Document document = new Document(PageSize.A4, 50, 50, 70, 50);
        PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream(pdfPath));
        document.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, BaseColor.BLACK);
        Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 12);
        Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);

        // Add Logo Top Left
        try {
            Image logo = Image.getInstance(logoPath);
            logo.setAbsolutePosition(50, 750);
            logo.scaleToFit(80, 80);
            document.add(logo);
        } catch (Exception e) {
            System.out.println("Logo image not found or failed to load.");
        }

        // Add Certificate Number Top Right
        Paragraph certNumPara = new Paragraph("Certificate No: " + certNumber, boldFont);
        certNumPara.setAlignment(Element.ALIGN_RIGHT);
        document.add(certNumPara);

        // Header
        Paragraph header = new Paragraph("Government College of Engineering, Kolhapur", titleFont);
        header.setAlignment(Element.ALIGN_CENTER);
        document.add(header);

        document.add(new Paragraph("An Institute of Government of Maharashtra Kolhapur", normalFont));
        document.add(new Paragraph("E-mail: gcoekolhapur@dtemaharashtra.gov.in | Website: https://gcoekolhapur.ac.in/", normalFont));
        document.add(new Paragraph("Phone: 0231-2521038", normalFont));
        document.add(Chunk.NEWLINE);

        // Certificate Title
        Paragraph certTitle = new Paragraph("BONAFIDE CERTIFICATE", titleFont);
        certTitle.setAlignment(Element.ALIGN_CENTER);
        document.add(certTitle);
        document.add(Chunk.NEWLINE);

        // ✅ Updated Certificate Body to include "year"
        String body = String.format(
            "This is to certify that Shri/Miss %s (PRN No: %s) is a Bonafide student of this Institute, enrolled in %s Year of Degree Course in %s during the academic year 2024 – 2025. "
            + "He/She bears a good moral character.\n\nThis certificate is issued for the purpose of %s.",
            name.toUpperCase(), rollNo, year, course.toUpperCase(), purpose
        );

        Paragraph bodyPara = new Paragraph(body, normalFont);
        bodyPara.setAlignment(Element.ALIGN_JUSTIFIED);
        bodyPara.setSpacingAfter(20);
        document.add(bodyPara);

        // QR Code image
        Image qrImage = Image.getInstance(qrPath);
        qrImage.setAbsolutePosition(450, 120);
        qrImage.scaleAbsolute(100, 100);
        document.add(qrImage);

        // Footer with date and signature
        Paragraph datePara = new Paragraph("Date:  " + LocalDate.now(), normalFont);
        datePara.setSpacingBefore(30);
        document.add(datePara);

        document.add(new Paragraph("Principal", boldFont));
        document.add(new Paragraph("Government College of Engineering, Kolhapur", normalFont));

        document.close();
        return pdfPath;
    }
    
}
