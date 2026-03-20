package com.baseagent.controller;

import com.baseagent.dto.CapabilityResponse;
import com.baseagent.service.CapabilitiesService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/capabilities")
@RequiredArgsConstructor
public class CapabilitiesController {

    private final CapabilitiesService capabilitiesService;

    @GetMapping
    public ResponseEntity<List<CapabilityResponse>> getCapabilities(
            @RequestParam(required = false) String systemId) {
        return ResponseEntity.ok(capabilitiesService.listCapabilities(systemId));
    }
}
