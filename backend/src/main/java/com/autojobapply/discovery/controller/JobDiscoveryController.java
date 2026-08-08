package com.autojobapply.discovery.controller;

import com.autojobapply.discovery.dto.DiscoveryDtos.DiscoveryRunResponse;
import com.autojobapply.discovery.dto.DiscoveryDtos.StartDiscoveryRequest;
import com.autojobapply.discovery.service.JobDiscoveryService;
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
@RequestMapping("/api/v1/discovery")
public class JobDiscoveryController {

    private final JobDiscoveryService jobDiscoveryService;

    public JobDiscoveryController(JobDiscoveryService jobDiscoveryService) {
        this.jobDiscoveryService = jobDiscoveryService;
    }

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public DiscoveryRunResponse start(@Valid @RequestBody StartDiscoveryRequest request) {
        return jobDiscoveryService.start(request);
    }

    @GetMapping("/runs")
    public List<DiscoveryRunResponse> list() {
        return jobDiscoveryService.listMine();
    }

    @GetMapping("/runs/{runId}")
    public DiscoveryRunResponse get(@PathVariable UUID runId) {
        return jobDiscoveryService.get(runId);
    }
}
