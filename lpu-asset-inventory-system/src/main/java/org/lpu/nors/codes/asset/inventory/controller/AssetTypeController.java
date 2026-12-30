package org.lpu.nors.codes.asset.inventory.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.inventory.dto.AssetTypeDtos.AssetTypeRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetTypeDtos.AssetTypeResponse;
import org.lpu.nors.codes.asset.inventory.service.AssetTypeService;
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
@RequestMapping("/api/asset-types")
public class AssetTypeController {

    private final AssetTypeService assetTypeService;

    public AssetTypeController(AssetTypeService assetTypeService) {
        this.assetTypeService = assetTypeService;
    }

    @GetMapping
    public List<AssetTypeResponse> list() {
        return assetTypeService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssetTypeResponse create(@Valid @RequestBody AssetTypeRequest request) {
        return assetTypeService.create(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public AssetTypeResponse update(@PathVariable UUID id, @Valid @RequestBody AssetTypeRequest request) {
        return assetTypeService.update(id, request, CurrentUser.require());
    }
}
