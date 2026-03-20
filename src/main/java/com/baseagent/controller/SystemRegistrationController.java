package com.baseagent.controller;

import com.baseagent.dto.CreateSystemRequest;
import com.baseagent.dto.SystemResponse;
import com.baseagent.dto.UpdateSystemRequest;
import com.baseagent.model.SystemManifest;
import com.baseagent.service.SystemRegistryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/systems")
@RequiredArgsConstructor
public class SystemRegistrationController {

    private final SystemRegistryService systemRegistryService;

    @PostMapping
    public ResponseEntity<SystemResponse> createSystem(@Valid @RequestBody CreateSystemRequest request) {
        SystemManifest manifest = systemRegistryService.registerSystem(toManifest(request));
        return ResponseEntity.ok(SystemResponse.fromManifest(manifest));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SystemResponse> updateSystem(@PathVariable String id,
                                                       @Valid @RequestBody UpdateSystemRequest request) {
        SystemManifest manifest = systemRegistryService.updateSystem(id, toManifest(id, request));
        return ResponseEntity.ok(SystemResponse.fromManifest(manifest));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSystem(@PathVariable String id) {
        systemRegistryService.deleteSystem(id);
        return ResponseEntity.noContent().build();
    }

    private SystemManifest toManifest(CreateSystemRequest request) {
        return SystemManifest.builder()
                .id(request.getId())
                .name(request.getName())
                .description(request.getDescription())
                .keywords(request.getKeywords())
                .mode(request.getMode())
                .endpoint(request.getEndpoint())
                .inputSchema(request.getInputSchema())
                .outputSchema(request.getOutputSchema())
                .riskLevel(request.getRiskLevel())
                .outputReviewRequired(request.isOutputReviewRequired())
                .startupCommand(request.getStartupCommand())
                .shutdownCommand(request.getShutdownCommand())
                .timeoutSeconds(request.getTimeoutSeconds())
                .build();
    }

    private SystemManifest toManifest(String id, UpdateSystemRequest request) {
        return SystemManifest.builder()
                .id(id)
                .name(request.getName())
                .description(request.getDescription())
                .keywords(request.getKeywords())
                .mode(request.getMode())
                .endpoint(request.getEndpoint())
                .inputSchema(request.getInputSchema())
                .outputSchema(request.getOutputSchema())
                .riskLevel(request.getRiskLevel())
                .outputReviewRequired(request.isOutputReviewRequired())
                .startupCommand(request.getStartupCommand())
                .shutdownCommand(request.getShutdownCommand())
                .timeoutSeconds(request.getTimeoutSeconds())
                .build();
    }
}
