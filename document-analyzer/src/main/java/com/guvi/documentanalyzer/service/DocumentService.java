package com.guvi.documentanalyzer.service;

import java.io.File;
import java.io.InputStream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import net.sourceforge.tess4j.Tesseract;

@Service
public class DocumentService {

    // ================= MAIN METHOD =================
    public String processDocument(MultipartFile file) throws Exception {

        String contentType = file.getContentType();
        String text = "";

        System.out.println("File Type: " + contentType);

        // ---------- PDF ----------
        if ("application/pdf".equals(contentType)) {
            text = extractTextFromPDF(file);
        }

        // ---------- DOCX ----------
        else if ("application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                .equals(contentType)) {
            text = extractTextFromWord(file);
        }

        // ---------- IMAGE (OCR) ----------
        else if (contentType != null &&
                (contentType.equals("image/png")
                || contentType.equals("image/jpeg")
                || contentType.equals("image/jpg"))) {

            text = extractTextFromImage(file);
        }

        else {
            throw new Exception("Unsupported file type");
        }

        // ✅ CLEAN TEXT (Fix empty summary issue)
        text = cleanText(text);

        System.out.println("Extracted Text Length: " + text.length());

        return generateSummary(text);
    }

    // ================= PDF =================
    private String extractTextFromPDF(MultipartFile file) throws Exception {

        try (InputStream is = file.getInputStream();
             PDDocument document = PDDocument.load(is)) {

            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            // ✅ If PDF has no readable text → use OCR
            if (text == null || text.trim().length() < 10) {
                System.out.println("PDF has no text. Switching to OCR...");
                return extractTextFromImage(file);
            }

            return text;
        }
    }

    // ================= DOCX =================
    private String extractTextFromWord(MultipartFile file) throws Exception {

        try (InputStream is = file.getInputStream();
             XWPFDocument doc = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {

            return extractor.getText();
        }
    }

    // ================= IMAGE OCR =================
    private String extractTextFromImage(MultipartFile file) throws Exception {

        File tempFile = File.createTempFile("upload", ".png");
        file.transferTo(tempFile);

        Tesseract tesseract = new Tesseract();

        // ✅ Change path if different in your system
        tesseract.setDatapath("C:\\Program Files\\Tesseract-OCR\\tessdata");
        tesseract.setLanguage("eng");

        String result = tesseract.doOCR(tempFile);

        tempFile.delete();

        return result;
    }

    // ================= TEXT CLEANING =================
    private String cleanText(String text) {

        if (text == null) return "";

        // remove multiple spaces/newlines/tabs
        text = text.replaceAll("\\s+", " ").trim();

        return text;
    }

    // ================= SUMMARY =================
    private String generateSummary(String text) {

        if (text == null || text.trim().length() < 5) {
            return "{\"summary\":\"No readable text found\",\"content\":\"\"}";
        }

        String summary =
                text.substring(0, Math.min(200, text.length()));

        return "{"
                + "\"summary\":\"" + summary.replace("\"", "") + "\","
                + "\"content\":\"" + text.replace("\"", "") + "\""
                + "}";
    }
}