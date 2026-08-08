package com.autojobapply.matching.controller;

import com.autojobapply.matching.dto.MatchingDtos.MatchJobRequest;
import com.autojobapply.matching.dto.MatchingDtos.MatchResponse;
import com.autojobapply.matching.service.JobMatchingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/matches")
public class MatchingController {

    private final JobMatchingService jobMatchingService;

    public MatchingController(JobMatchingService jobMatchingService) {
        this.jobMatchingService = jobMatchingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse match(@Valid @RequestBody MatchJobRequest request) {
        return jobMatchingService.match(request);
    }

    @GetMapping
    public List<MatchResponse> list() {
        return jobMatchingService.listMine();
    }

    @GetMapping("/{matchId}")
    public MatchResponse get(@PathVariable UUID matchId) {
        return jobMatchingService.get(matchId);
    }
}
