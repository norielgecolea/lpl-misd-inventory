package org.lpu.nors.codes.asset.inventory.service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.inventory.dto.AssetTypeDtos.AssetTypeRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetTypeDtos.AssetTypeResponse;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.inventory.model.AssetType;
import org.lpu.nors.codes.asset.inventory.repository.AssetTypeRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssetTypeService {

    private final AssetTypeRepository assetTypeRepository;
    private final AuditService auditService;

    public AssetTypeService(AssetTypeRepository assetTypeRepository, AuditService auditService) {
        this.assetTypeRepository = assetTypeRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AssetTypeResponse> list() {
        return assetTypeRepository.findAllByOrderByNameAsc().stream().map(AssetTypeResponse::from).toList();
    }

    @Transactional
    public AssetTypeResponse create(AssetTypeRequest request, AuthenticatedUser actor) {
        String code = normalizeCode(request.code());
        if (assetTypeRepository.existsByCodeIgnoreCase(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That asset type code is already in use");
        }
        AssetType type = new AssetType();
        apply(type, request, code);
        assetTypeRepository.save(type);
        auditService.record(actor, "CREATE_ASSET_TYPE", "ASSET_TYPE", type.getId(), type.getCode());
        return AssetTypeResponse.from(type);
    }

    @Transactional
    public AssetTypeResponse update(UUID id, AssetTypeRequest request, AuthenticatedUser actor) {
        AssetType type = require(id);
        String code = normalizeCode(request.code());
        assetTypeRepository.findByCodeIgnoreCase(code).ifPresent(found -> {
            if (!found.getId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That asset type code is already in use");
            }
        });
        apply(type, request, code);
        assetTypeRepository.save(type);
        auditService.record(actor, "UPDATE_ASSET_TYPE", "ASSET_TYPE", type.getId(), type.getCode());
        return AssetTypeResponse.from(type);
    }

    public AssetType require(UUID id) {
        return assetTypeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset type was not found"));
    }

    public AssetType requireActiveByCode(String code) {
        AssetType type = assetTypeRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown asset type"));
        if (!type.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That asset type is inactive");
        }
        return type;
    }

    public AssetType requireForCategory(AssetCategory category) {
        return requireActiveByCode(category.name());
    }

    private static void apply(AssetType type, AssetTypeRequest request, String code) {
        type.setCode(code);
        type.setName(Texts.required(request.name(), "Name"));
        type.setAssetGroup(request.assetGroup());
        type.setUsefulLifeYears(request.usefulLifeYears());
        type.setRequiresComputerSpec(request.requiresComputerSpec());
        type.setActive(request.active());
    }

    private static String normalizeCode(String code) {
        String value = Texts.required(code, "Code").toUpperCase(Locale.ROOT).replace(' ', '_');
        try {
            AssetCategory.valueOf(value);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Asset type codes must match a supported hardware category");
        }
        return value;
    }
}
