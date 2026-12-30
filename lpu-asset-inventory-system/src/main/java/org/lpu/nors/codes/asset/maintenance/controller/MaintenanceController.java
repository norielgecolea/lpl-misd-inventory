package org.lpu.nors.codes.asset.maintenance.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.maintenance.dto.MaintenanceDtos.MaintenanceRequest;
import org.lpu.nors.codes.asset.maintenance.dto.MaintenanceDtos.MaintenanceResponse;
import org.lpu.nors.codes.asset.maintenance.dto.MaintenanceDtos.MaintenanceUpdateRequest;
import org.lpu.nors.codes.asset.maintenance.service.MaintenanceService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    public List<MaintenanceResponse> list() {
        return maintenanceService.list();
    }

    @GetMapping("/assets/{assetId}")
    public List<MaintenanceResponse> forAsset(@PathVariable UUID assetId) {
        return maintenanceService.forAsset(assetId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaintenanceResponse open(@Valid @RequestBody MaintenanceRequest request) {
        return maintenanceService.open(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public MaintenanceResponse update(@PathVariable UUID id, @RequestBody MaintenanceUpdateRequest request) {
        return maintenanceService.update(id, request, CurrentUser.require());
    }
}
