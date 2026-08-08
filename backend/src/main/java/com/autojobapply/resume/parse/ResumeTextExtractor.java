package com.autojobapply.resume.parse;

import com.autojobapply.common.exception.Exceptions;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
public class ResumeTextExtractor {

    public String extract(byte[] content, String contentType, String filename) {
        if (content == null || content.length == 0) {
            throw Exceptions.badRequest("Empty resume file");
        }
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        try {
            if (type.contains("pdf") || name.endsWith(".pdf")) {
                return extractPdf(content);
            }
            if (type.contains("wordprocessingml") || name.endsWith(".docx")) {
                return extractDocx(content);
            }
            if (type.contains("text/plain") || name.endsWith(".txt")) {
                return new String(content, StandardCharsets.UTF_8);
            }
            throw Exceptions.badRequest("Unsupported resume file type");
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw Exceptions.badRequest("Unable to parse resume file");
        }
    }

    private String extractPdf(byte[] content) throws Exception {
        try (PDDocument document = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            if (text == null || text.isBlank()) {
                throw Exceptions.badRequest("PDF contained no extractable text");
            }
            return text;
        }
    }

    private String extractDocx(byte[] content) throws Exception {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content))) {
            StringBuilder builder = new StringBuilder();
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                if (paragraph.getText() != null && !paragraph.getText().isBlank()) {
                    builder.append(paragraph.getText()).append('\n');
                }
            }
            String text = builder.toString().trim();
            if (text.isBlank()) {
                throw Exceptions.badRequest("DOCX contained no extractable text");
            }
            return text;
        }
    }
}
