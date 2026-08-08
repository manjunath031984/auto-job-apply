package com.autojobapply.resume;

import com.autojobapply.common.config.AppProperties;
import com.autojobapply.resume.parse.ResumeChunker;
import com.autojobapply.resume.parse.ResumeSectionDetector;
import com.autojobapply.resume.parse.ResumeTextExtractor;
import com.autojobapply.resume.service.ResumeProcessingService;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumeParsingUnitTest {

    private ResumeTextExtractor extractor;
    private ResumeSectionDetector detector;
    private ResumeChunker chunker;

    @BeforeEach
    void setUp() {
        extractor = new ResumeTextExtractor();
        detector = new ResumeSectionDetector();
        AppProperties props = new AppProperties();
        props.getResume().setChunkSize(50);
        props.getResume().setChunkOverlap(10);
        chunker = new ResumeChunker(props);
    }

    @Test
    void parsesTxtContent() {
        String text = extractor.extract("Skills\nJava, Spring".getBytes(StandardCharsets.UTF_8), "text/plain", "resume.txt");
        assertThat(text).contains("Java");
    }

    @Test
    void parsesDocxContent() throws Exception {
        byte[] docx = createMinimalDocx("SKILLS\nJava and Spring Boot");
        String text = extractor.extract(
                docx,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "resume.docx"
        );
        assertThat(text).containsIgnoringCase("Java");
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> extractor.extract(new byte[0], "text/plain", "empty.txt"))
                .hasMessageContaining("Empty");
    }

    @Test
    void rejectsCorruptedPdf() {
        assertThatThrownBy(() -> extractor.extract("not-a-pdf".getBytes(StandardCharsets.UTF_8), "application/pdf", "bad.pdf"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void detectsSectionsAndChunks() {
        String resume = """
                SUMMARY
                Backend engineer

                SKILLS
                Java, Spring Boot

                EXPERIENCE
                Built APIs with Java
                """;
        var sections = detector.detect(resume);
        assertThat(sections).extracting(ResumeSectionDetector.DetectedSection::type)
                .contains("SUMMARY", "SKILLS", "EXPERIENCE");
        assertThat(chunker.chunk(resume)).isNotEmpty();
    }

    @Test
    void sanitizesMaliciousFilenames() {
        String safe = ResumeProcessingService.sanitizeFilename("../../etc/passwd.pdf");
        assertThat(safe).isEqualTo("passwd.pdf");
        assertThatThrownBy(() -> ResumeProcessingService.sanitizeFilename("../.."))
                .hasMessageContaining("Invalid filename");
    }

    private byte[] createMinimalDocx(String content) throws Exception {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             XWPFDocument document = new XWPFDocument()) {
            document.createParagraph().createRun().setText(content);
            document.write(out);
            return out.toByteArray();
        }
    }
}
