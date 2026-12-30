package org.lpu.nors.codes.asset.inventory.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalRequestBody;
import org.lpu.nors.codes.asset.disposal.dto.DisposalDtos.DisposalResponse;
import org.lpu.nors.codes.asset.disposal.service.DisposalService;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.AssetRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.AssetResponse;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.RetireAssetRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.UnretireAssetRequest;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.inventory.model.AssetGroup;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.service.AssetService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetService assetService;
    private final DisposalService disposalService;

    public AssetController(AssetService assetService, DisposalService disposalService) {
        this.assetService = assetService;
        this.disposalService = disposalService;
    }

    @GetMapping
    public PageResponse<AssetResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID locationId,
            @RequestParam(required = false) AssetCategory category,
            @RequestParam(required = false) AssetGroup assetGroup,
            @RequestParam(required = false) AssetStatus status,
            @RequestParam(required = false) Boolean assigned,
            @RequestParam(required = false) Integer warrantyWithinDays,
            @RequestParam(required = false) Integer eolWithinDays,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return assetService.list(
                q, departmentId, locationId, category, assetGroup, status, assigned,
                warrantyWithinDays, eolWithinDays, page, size
        );
    }

    @GetMapping("/lookup")
    public AssetResponse lookup(@RequestParam String code) {
        return assetService.lookup(code);
    }

    @GetMapping("/next-tag")
    public java.util.Map<String, String> nextTag() {
        return java.util.Map.of("assetTag", assetService.nextTag());
    }

    @GetMapping("/{id}")
    public AssetResponse get(@PathVariable UUID id) {
        return assetService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssetResponse create(@Valid @RequestBody AssetRequest request) {
        return assetService.create(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public AssetResponse update(@PathVariable UUID id, @Valid @RequestBody AssetRequest request) {
        return assetService.update(id, request, CurrentUser.require());
    }

    @PostMapping("/{id}/retire")
    public DisposalResponse retire(@PathVariable UUID id, @RequestBody(required = false) RetireAssetRequest request) {
        String reason = request == null || request.reason() == null || request.reason().isBlank()
                ? "Retired"
                : request.reason();
        return disposalService.request(id, new DisposalRequestBody(reason, null), CurrentUser.require());
    }

    @PostMapping("/{id}/unretire")
    public AssetResponse unretire(@PathVariable UUID id, @RequestBody(required = false) UnretireAssetRequest request) {
        return assetService.unretire(id, request == null ? null : request.status(), CurrentUser.require());
    }
}
