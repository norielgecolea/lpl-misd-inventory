package org.lpu.nors.codes.asset.lifecycle.controller;

import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.lifecycle.dto.LifecycleDtos.LifecycleEventResponse;
import org.lpu.nors.codes.asset.lifecycle.service.LifecycleService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assets/{assetId}/lifecycle")
public class LifecycleController {

    private final LifecycleService lifecycleService;

    public LifecycleController(LifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @GetMapping
    public List<LifecycleEventResponse> timeline(@PathVariable UUID assetId) {
        return lifecycleService.timeline(assetId);
    }
}
