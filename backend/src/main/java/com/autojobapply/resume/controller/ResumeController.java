package com.autojobapply.resume.controller;

import com.autojobapply.resume.dto.ResumeDtos.CreateResumeChunkRequest;
import com.autojobapply.resume.dto.ResumeDtos.CreateResumeRequest;
import com.autojobapply.resume.dto.ResumeDtos.CreateResumeVersionRequest;
import com.autojobapply.resume.dto.ResumeDtos.ResumeChunkResponse;
import com.autojobapply.resume.dto.ResumeDtos.ResumeResponse;
import com.autojobapply.resume.dto.ResumeDtos.ResumeSectionResponse;
import com.autojobapply.resume.dto.ResumeDtos.ResumeVersionResponse;
import com.autojobapply.resume.dto.ResumeDtos.UpdateResumeRequest;
import com.autojobapply.resume.service.ResumeProcessingService;
import com.autojobapply.resume.service.ResumeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ResumeController {

    private final ResumeService resumeService;
    private final ResumeProcessingService resumeProcessingService;

    public ResumeController(ResumeService resumeService, ResumeProcessingService resumeProcessingService) {
        this.resumeService = resumeService;
        this.resumeProcessingService = resumeProcessingService;
    }

    @GetMapping("/resumes")
    public List<ResumeResponse> list() {
        return resumeService.listMine();
    }

    @PostMapping("/resumes")
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeResponse create(@Valid @RequestBody CreateResumeRequest request) {
        return resumeService.create(request);
    }

    @PostMapping(value = "/resumes/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeResponse upload(
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "primary", required = false) Boolean primary
    ) {
        return resumeService.get(resumeProcessingService.uploadAndProcess(file, title, primary).getId());
    }

    @PostMapping("/resumes/{resumeId}/reprocess")
    public ResumeResponse reprocess(@PathVariable UUID resumeId) {
        return resumeService.get(resumeProcessingService.reprocess(resumeId).getId());
    }

    @GetMapping("/resumes/{resumeId}")
    public ResumeResponse get(@PathVariable UUID resumeId) {
        return resumeService.get(resumeId);
    }

    @PutMapping("/resumes/{resumeId}")
    public ResumeResponse update(@PathVariable UUID resumeId, @Valid @RequestBody UpdateResumeRequest request) {
        return resumeService.update(resumeId, request);
    }

    @DeleteMapping("/resumes/{resumeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID resumeId) {
        resumeService.delete(resumeId);
    }

    @GetMapping("/resumes/{resumeId}/versions")
    public List<ResumeVersionResponse> listVersions(@PathVariable UUID resumeId) {
        return resumeService.listVersions(resumeId);
    }

    @PostMapping("/resumes/{resumeId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeVersionResponse createVersion(
            @PathVariable UUID resumeId,
            @Valid @RequestBody CreateResumeVersionRequest request
    ) {
        return resumeService.createVersion(resumeId, request);
    }

    @GetMapping("/resume-versions/{versionId}")
    public ResumeVersionResponse getVersion(@PathVariable UUID versionId) {
        return resumeService.getVersion(versionId);
    }

    @GetMapping("/resume-versions/{versionId}/sections")
    public List<ResumeSectionResponse> listSections(@PathVariable UUID versionId) {
        return resumeService.listSections(versionId);
    }

    @GetMapping("/resume-versions/{versionId}/chunks")
    public List<ResumeChunkResponse> listChunks(@PathVariable UUID versionId) {
        return resumeService.listChunks(versionId);
    }

    @PostMapping("/resume-versions/{versionId}/chunks")
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeChunkResponse createChunk(
            @PathVariable UUID versionId,
            @Valid @RequestBody CreateResumeChunkRequest request
    ) {
        return resumeService.createChunk(versionId, request);
    }

    @GetMapping("/resume-chunks/{chunkId}")
    public ResumeChunkResponse getChunk(@PathVariable UUID chunkId) {
        return resumeService.getChunk(chunkId);
    }
}
