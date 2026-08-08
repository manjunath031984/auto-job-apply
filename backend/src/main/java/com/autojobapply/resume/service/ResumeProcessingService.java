package com.autojobapply.resume.service;

import com.autojobapply.ai.client.EmbeddingClient;
import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.resume.domain.Resume;
import com.autojobapply.resume.domain.ResumeChunk;
import com.autojobapply.resume.domain.ResumeSection;
import com.autojobapply.resume.domain.ResumeVersion;
import com.autojobapply.resume.parse.ResumeChunker;
import com.autojobapply.resume.parse.ResumeSectionDetector;
import com.autojobapply.resume.parse.ResumeTextExtractor;
import com.autojobapply.resume.repository.ResumeChunkRepository;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.repository.ResumeSectionRepository;
import com.autojobapply.resume.repository.ResumeVersionRepository;
import com.autojobapply.resume.storage.ObjectStorageClient;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ResumeProcessingService {

    private static final Logger log = LoggerFactory.getLogger(ResumeProcessingService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx", "txt");

    private final ResumeRepository resumeRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final ResumeChunkRepository resumeChunkRepository;
    private final ResumeSectionRepository resumeSectionRepository;
    private final ObjectStorageClient objectStorageClient;
    private final ResumeTextExtractor textExtractor;
    private final ResumeSectionDetector sectionDetector;
    private final ResumeChunker resumeChunker;
    private final EmbeddingClient embeddingClient;
    private final ResumeEmbeddingRepository embeddingRepository;
    private final AppProperties appProperties;

    public ResumeProcessingService(
            ResumeRepository resumeRepository,
            ResumeVersionRepository resumeVersionRepository,
            ResumeChunkRepository resumeChunkRepository,
            ResumeSectionRepository resumeSectionRepository,
            ObjectStorageClient objectStorageClient,
            ResumeTextExtractor textExtractor,
            ResumeSectionDetector sectionDetector,
            ResumeChunker resumeChunker,
            EmbeddingClient embeddingClient,
            ResumeEmbeddingRepository embeddingRepository,
            AppProperties appProperties
    ) {
        this.resumeRepository = resumeRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.resumeChunkRepository = resumeChunkRepository;
        this.resumeSectionRepository = resumeSectionRepository;
        this.objectStorageClient = objectStorageClient;
        this.textExtractor = textExtractor;
        this.sectionDetector = sectionDetector;
        this.resumeChunker = resumeChunker;
        this.embeddingClient = embeddingClient;
        this.embeddingRepository = embeddingRepository;
        this.appProperties = appProperties;
    }

    @Transactional
    public Resume uploadAndProcess(MultipartFile file, String title, Boolean primary) {
        UUID userId = SecurityUtils.currentUserId();
        validateFile(file);
        String safeName = sanitizeFilename(file.getOriginalFilename());
        String contentType = resolveContentType(file, safeName);
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw Exceptions.badRequest("Unable to read uploaded file");
        }

        Resume resume = new Resume(userId, title == null || title.isBlank() ? stripExtension(safeName) : title.trim());
        resume.setOriginalFilename(safeName);
        resume.setContentType(contentType);
        resume.setFileSizeBytes((long) bytes.length);
        resume.setStatus("PROCESSING");
        resume.setProcessingStartedAt(Instant.now());
        if (Boolean.TRUE.equals(primary)) {
            resumeRepository.clearPrimaryForUser(userId);
            resume.setPrimaryResume(true);
        }
        resume = resumeRepository.save(resume);

        String storagePath = userId + "/" + resume.getId() + "/" + safeName;
        resume.setStoragePath(storagePath);
        objectStorageClient.upload(storagePath, bytes, contentType);
        resumeRepository.save(resume);

        try {
            processBytes(resume, bytes, contentType, safeName);
            resume.setStatus("PARSED");
            resume.setFailureReason(null);
            resume.setProcessingCompletedAt(Instant.now());
            return resumeRepository.save(resume);
        } catch (RuntimeException ex) {
            log.warn("Resume processing failed resumeId={}", resume.getId());
            resume.setStatus("FAILED");
            resume.setFailureReason(safeFailureMessage(ex));
            resume.setProcessingCompletedAt(Instant.now());
            resumeRepository.save(resume);
            throw ex;
        }
    }

    @Transactional
    public Resume reprocess(UUID resumeId) {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> Exceptions.notFound("Resume not found"));
        SecurityUtils.requireSelfOrAdmin(resume.getUserId());
        if (resume.getStoragePath() == null) {
            throw Exceptions.badRequest("Resume has no stored file");
        }
        byte[] bytes = objectStorageClient.download(resume.getStoragePath());
        resume.setStatus("PROCESSING");
        resume.setProcessingStartedAt(Instant.now());
        resume.setFailureReason(null);
        resumeRepository.save(resume);
        try {
            processBytes(resume, bytes, resume.getContentType(), resume.getOriginalFilename());
            resume.setStatus("PARSED");
            resume.setProcessingCompletedAt(Instant.now());
            return resumeRepository.save(resume);
        } catch (RuntimeException ex) {
            resume.setStatus("FAILED");
            resume.setFailureReason(safeFailureMessage(ex));
            resume.setProcessingCompletedAt(Instant.now());
            resumeRepository.save(resume);
            throw ex;
        }
    }

    private void processBytes(Resume resume, byte[] bytes, String contentType, String filename) {
        String text = textExtractor.extract(bytes, contentType, filename);
        var sections = sectionDetector.detect(text);
        int nextVersion = resumeVersionRepository.findMaxVersionNumber(resume.getId()) + 1;
        ResumeVersion version = new ResumeVersion(resume.getId(), resume.getUserId(), nextVersion, text);
        version.setParsedJson(sectionDetector.toParsedJson(sections));
        version.setStoragePath(resume.getStoragePath());
        version = resumeVersionRepository.save(version);

        for (var section : sections) {
            resumeSectionRepository.save(new ResumeSection(
                    version.getId(),
                    resume.getUserId(),
                    section.normalizedType(),
                    section.title(),
                    section.content(),
                    section.sortOrder()
            ));
        }

        List<String> chunkTexts = resumeChunker.chunk(text);
        if (chunkTexts.isEmpty()) {
            throw Exceptions.badRequest("Resume produced no chunks");
        }
        List<float[]> embeddings = embeddingClient.embed(chunkTexts);
        if (embeddings.size() != chunkTexts.size()) {
            throw Exceptions.badRequest("Embedding count mismatch");
        }
        for (int i = 0; i < chunkTexts.size(); i++) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("sectionType", inferSectionType(sections, chunkTexts.get(i)));
            ResumeChunk chunk = new ResumeChunk(version.getId(), resume.getUserId(), i, chunkTexts.get(i));
            chunk.setMetadata(metadata);
            chunk = resumeChunkRepository.save(chunk);
            resumeChunkRepository.flush();
            embeddingRepository.updateEmbedding(chunk.getId(), resume.getUserId(), embeddings.get(i));
        }
    }

    private String inferSectionType(List<ResumeSectionDetector.DetectedSection> sections, String chunk) {
        for (var section : sections) {
            if (chunk.length() > 40 && section.content().contains(chunk.substring(0, Math.min(40, chunk.length())))) {
                return section.normalizedType();
            }
        }
        return "OTHER";
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw Exceptions.badRequest("Resume file is required");
        }
        if (file.getSize() > appProperties.getResume().getMaxFileSizeBytes()) {
            throw Exceptions.badRequest("Resume file exceeds size limit");
        }
        String filename = sanitizeFilename(file.getOriginalFilename());
        String extension = extensionOf(filename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw Exceptions.badRequest("Unsupported resume file extension");
        }
        String contentType = resolveContentType(file, filename);
        boolean allowed = appProperties.getResume().getAllowedContentTypes().stream()
                .anyMatch(type -> contentType.equalsIgnoreCase(type));
        if (!allowed && !extension.equals("txt") && !extension.equals("pdf") && !extension.equals("docx")) {
            throw Exceptions.badRequest("Unsupported resume MIME type");
        }
    }

    private String resolveContentType(MultipartFile file, String safeName) {
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank() && !contentType.equals("application/octet-stream")) {
            return contentType;
        }
        return switch (extensionOf(safeName)) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default -> "text/plain";
        };
    }

    public static String sanitizeFilename(String original) {
        if (original == null || original.isBlank()) {
            throw Exceptions.badRequest("Filename is required");
        }
        String name = original.replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\r\\n\\t\\u0000]", "");
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.isBlank() || name.equals(".") || name.equals("..")) {
            throw Exceptions.badRequest("Invalid filename");
        }
        if (name.length() > 180) {
            name = name.substring(name.length() - 180);
        }
        return name;
    }

    private static String extensionOf(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private static String stripExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        return idx > 0 ? filename.substring(0, idx) : filename;
    }

    private static String safeFailureMessage(RuntimeException ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return "Resume processing failed";
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
