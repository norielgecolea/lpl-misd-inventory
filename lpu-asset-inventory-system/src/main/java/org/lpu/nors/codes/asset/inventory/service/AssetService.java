package org.lpu.nors.codes.asset.inventory.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.model.AssetAssignment;
import org.lpu.nors.codes.asset.assignment.repository.AssetAssignmentRepository;
import org.lpu.nors.codes.asset.assignment.service.AssignmentService;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.PageResponse;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.AssetRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.AssetResponse;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.ComputerSpecificationRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.RetireAssetRequest;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.model.ComputerSpecification;
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.inventory.model.FormFactor;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.organization.service.DepartmentService;
import org.lpu.nors.codes.asset.recommendation.repository.RecommendationRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssetService {

    private final AssetRepository assetRepository;
    private final AssetAssignmentRepository assignmentRepository;
    private final AssignmentService assignmentService;
    private final DepartmentService departmentService;
    private final AuditService auditService;
    private final RecommendationRepository recommendationRepository;
    private final EntityManager entityManager;

    public AssetService(
            AssetRepository assetRepository,
            AssetAssignmentRepository assignmentRepository,
            AssignmentService assignmentService,
            DepartmentService departmentService,
            AuditService auditService,
            RecommendationRepository recommendationRepository,
            EntityManager entityManager
    ) {
        this.assetRepository = assetRepository;
        this.assignmentRepository = assignmentRepository;
        this.assignmentService = assignmentService;
        this.departmentService = departmentService;
        this.auditService = auditService;
        this.recommendationRepository = recommendationRepository;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public PageResponse<AssetResponse> list(
            String query,
            UUID departmentId,
            AssetCategory category,
            AssetStatus status,
            int page,
            int size
    ) {
        int pageSize = Math.min(Math.max(size, 1), 500);
        int pageIndex = Math.max(page, 0);
        var result = assetRepository.findAll(
                filter(query, departmentId, category, status),
                PageRequest.of(pageIndex, pageSize, Sort.by("assetTag").ascending())
        );
        Map<UUID, AssetAssignment> custodians = custodians(result.getContent());
        List<AssetResponse> records = result.getContent().stream()
                .map(asset -> toResponse(asset, custodians.get(asset.getId())))
                .toList();
        return new PageResponse<>(records, result.getTotalElements(), pageIndex * pageSize, pageSize);
    }

    @Transactional(readOnly = true)
    public AssetResponse get(UUID id) {
        Asset asset = require(id);
        AssetAssignment custodian = assignmentRepository.findByAsset_IdAndReleasedAtIsNull(id).orElse(null);
        return toResponse(asset, custodian);
    }

    @Transactional
    public AssetResponse create(AssetRequest request, AuthenticatedUser actor) {
        String tag = request.assetTag().trim();
        List<BundledAsset> bundled = bundledAssets(request, tag);
        ensureTagAvailable(tag, null);
        for (BundledAsset item : bundled) {
            ensureTagAvailable(item.tag(), null);
        }
        Asset asset = new Asset();
        apply(asset, request, true);
        assetRepository.saveAndFlush(asset);
        auditService.record(actor, "CREATE_ASSET", "ASSET", asset.getId(), tag + " " + asset.getCategory());
        saveBundled(asset, bundled, actor);
        return toResponse(asset, null);
    }

    @Transactional
    public AssetResponse update(UUID id, AssetRequest request, AuthenticatedUser actor) {
        Asset asset = require(id);
        String previousTag = asset.getAssetTag();
        String tag = request.assetTag().trim();
        ensureTagAvailable(tag, asset.getId());
        boolean unretiring = asset.getStatus() == AssetStatus.RETIRED && request.status() != AssetStatus.RETIRED;
        if (unretiring) {
            requireAdministrator(actor);
        }
        boolean retiring = request.status() == AssetStatus.RETIRED && asset.getStatus() != AssetStatus.RETIRED;
        apply(asset, request, false);
        if (retiring) {
            assignmentService.releaseActiveForAsset(asset, actor, "Asset retired");
            asset.setStatus(AssetStatus.RETIRED);
            asset.setRetiredAt(Instant.now());
        }
        assetRepository.saveAndFlush(asset);
        String action = retiring ? "RETIRE_ASSET" : unretiring ? "UNRETIRE_ASSET" : "UPDATE_ASSET";
        auditService.record(actor, action, "ASSET", asset.getId(), asset.getAssetTag());
        syncPeripherals(asset, previousTag, request, actor);
        AssetAssignment custodian = assignmentRepository.findByAsset_IdAndReleasedAtIsNull(id).orElse(null);
        return toResponse(asset, custodian);
    }

    @Transactional
    public AssetResponse retire(UUID id, RetireAssetRequest request, AuthenticatedUser actor) {
        Asset asset = require(id);
        if (asset.getStatus() == AssetStatus.RETIRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset is already retired");
        }
        String reason = Texts.trimToNull(request == null ? null : request.reason());
        assignmentService.releaseActiveForAsset(asset, actor, reason == null ? "Asset retired" : reason);
        asset.setStatus(AssetStatus.RETIRED);
        asset.setRetiredAt(Instant.now());
        assetRepository.save(asset);
        auditService.record(actor, "RETIRE_ASSET", "ASSET", asset.getId(), asset.getAssetTag());
        return toResponse(asset, null);
    }

    @Transactional
    public AssetResponse unretire(UUID id, AssetStatus status, AuthenticatedUser actor) {
        requireAdministrator(actor);
        Asset asset = require(id);
        if (asset.getStatus() != AssetStatus.RETIRED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset is not retired");
        }
        AssetStatus restored = status == null || status == AssetStatus.RETIRED ? AssetStatus.IN_SERVICE : status;
        asset.setStatus(restored);
        asset.setRetiredAt(null);
        assetRepository.save(asset);
        auditService.record(actor, "UNRETIRE_ASSET", "ASSET", asset.getId(), asset.getAssetTag() + " -> " + restored);
        return toResponse(asset, null);
    }

    private static void requireAdministrator(AuthenticatedUser actor) {
        if (actor.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only a super administrator can unretire an asset");
        }
    }

    public Asset require(UUID id) {
        return assetRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset was not found"));
    }

    private void apply(Asset asset, AssetRequest request, boolean creating) {
        AssetCategory previous = asset.getCategory();
        asset.setAssetTag(request.assetTag().trim());
        asset.setDescription(request.description().trim());
        asset.setBrand(Texts.trimToNull(request.brand()));
        asset.setModel(Texts.trimToNull(request.model()));
        asset.setSerialNumber(Texts.trimToNull(request.serialNumber()));
        asset.setDepartment(departmentService.requireActive(request.departmentId()));
        asset.setAcquiredOn(request.acquiredOn());
        asset.setNotes(Texts.trimToNull(request.notes()));

        if (!creating && previous == AssetCategory.COMPUTER && request.category() != AssetCategory.COMPUTER
                && asset.getSpecification() != null) {
            asset.setSpecification(null);
            asset.setCategory(request.category());
            assetRepository.saveAndFlush(asset);
        } else {
            asset.setCategory(request.category());
        }

        if (request.status() == AssetStatus.RETIRED) {
            if (creating) {
                asset.setStatus(AssetStatus.RETIRED);
                asset.setRetiredAt(Instant.now());
            } else if (asset.getStatus() == AssetStatus.RETIRED) {
                asset.setStatus(AssetStatus.RETIRED);
            }
        } else {
            asset.setStatus(request.status());
            asset.setRetiredAt(null);
        }
        applySpecification(asset, request.specification());
    }

    private void applySpecification(Asset asset, ComputerSpecificationRequest request) {
        if (asset.getCategory() != AssetCategory.COMPUTER) {
            if (request != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Only computer assets have computer specifications");
            }
            return;
        }
        if (request == null || request.formFactor() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Computer assets require a form factor");
        }
        ComputerSpecification specification = asset.getSpecification();
        if (specification == null) {
            specification = new ComputerSpecification();
            specification.setAsset(asset);
            asset.setSpecification(specification);
        }
        specification.setFormFactor(request.formFactor());
        specification.setProcessor(Texts.trimToNull(request.processor()));
        specification.setMemory(Texts.trimToNull(request.memory()));
        specification.setStorage(Texts.trimToNull(request.storage()));
        specification.setOperatingSystem(Texts.trimToNull(request.operatingSystem()));
        specification.setHostname(Texts.trimToNull(request.hostname()));
        specification.setMacAddress(Texts.trimToNull(request.macAddress()));
    }

    private void syncPeripherals(Asset mother, String previousTag, AssetRequest request, AuthenticatedUser actor) {
        if (mother.getCategory() != AssetCategory.COMPUTER) {
            removePeripheral(previousTag, "-M", AssetCategory.MOUSE, actor);
            removePeripheral(previousTag, "-K", AssetCategory.KEYBOARD, actor);
            removePeripheral(previousTag, "-MON", AssetCategory.MONITOR, actor);
            return;
        }
        boolean allInOne = mother.getSpecification() != null
                && mother.getSpecification().getFormFactor() == FormFactor.AIO;
        followPeripheral(mother, previousTag, "-M", AssetCategory.MOUSE, "Mouse", request.includeMouse(), actor);
        followPeripheral(mother, previousTag, "-K", AssetCategory.KEYBOARD, "Keyboard", request.includeKeyboard(), actor);
        Boolean monitor = allInOne ? Boolean.FALSE : request.includeMonitor();
        followPeripheral(mother, previousTag, "-MON", AssetCategory.MONITOR, "Monitor", monitor, actor);
    }

    private void followPeripheral(
            Asset mother,
            String previousTag,
            String suffix,
            AssetCategory category,
            String description,
            Boolean include,
            AuthenticatedUser actor
    ) {
        Optional<Asset> existing = assetRepository.findByAssetTagIgnoreCase(previousTag + suffix);
        if (Boolean.FALSE.equals(include)) {
            if (existing.isPresent() && existing.get().getCategory() == category) {
                deletePeripheral(existing.get(), actor);
            }
            return;
        }
        String wantedTag = mother.getAssetTag() + suffix;
        if (Boolean.TRUE.equals(include)) {
            if (existing.isEmpty()) {
                ensureTagAvailable(wantedTag, null);
                if (wantedTag.length() > 60) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "That asset tag is too long to add " + wantedTag);
                }
                saveBundled(mother, List.of(new BundledAsset(wantedTag, category, description)), actor);
                return;
            }
            Asset child = existing.get();
            if (child.getCategory() != category) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Asset tag " + child.getAssetTag() + " is already in use");
            }
            if (!child.getAssetTag().equalsIgnoreCase(wantedTag)) {
                ensureTagAvailable(wantedTag, child.getId());
                if (wantedTag.length() > 60) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "That asset tag is too long to add " + wantedTag);
                }
                child.setAssetTag(wantedTag);
            }
            copyLinkedDetails(mother, child);
            assetRepository.save(child);
            return;
        }
        if (existing.isPresent() && existing.get().getCategory() == category) {
            Asset child = existing.get();
            if (!child.getAssetTag().equalsIgnoreCase(wantedTag)) {
                ensureTagAvailable(wantedTag, child.getId());
                child.setAssetTag(wantedTag);
            }
            copyLinkedDetails(mother, child);
            assetRepository.save(child);
        }
    }

    private void removePeripheral(String previousTag, String suffix, AssetCategory category, AuthenticatedUser actor) {
        assetRepository.findByAssetTagIgnoreCase(previousTag + suffix)
                .filter(found -> found.getCategory() == category)
                .ifPresent(found -> deletePeripheral(found, actor));
    }

    private void deletePeripheral(Asset peripheral, AuthenticatedUser actor) {
        if (assignmentRepository.existsByAsset_Id(peripheral.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Asset " + peripheral.getAssetTag() + " has assignment history and cannot be deleted");
        }
        if (recommendationRepository.assetIsRecommended(peripheral.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Asset " + peripheral.getAssetTag() + " is on a recommendation and cannot be deleted");
        }
        entityManager.createNativeQuery("select set_config('asset.allow_peripheral_delete', 'on', true)").getSingleResult();
        auditService.record(actor, "DELETE_ASSET", "ASSET", peripheral.getId(), peripheral.getAssetTag());
        assetRepository.delete(peripheral);
        assetRepository.flush();
    }

    private static void copyLinkedDetails(Asset mother, Asset peripheral) {
        peripheral.setBrand(mother.getBrand());
        peripheral.setModel(mother.getModel());
        peripheral.setSerialNumber(mother.getSerialNumber());
        peripheral.setAcquiredOn(mother.getAcquiredOn());
    }

    private void saveBundled(Asset asset, List<BundledAsset> bundled, AuthenticatedUser actor) {
        for (BundledAsset item : bundled) {
            Asset extra = new Asset();
            extra.setAssetTag(item.tag());
            extra.setCategory(item.category());
            extra.setDescription(item.description());
            extra.setDepartment(asset.getDepartment());
            extra.setStatus(asset.getStatus());
            extra.setRetiredAt(asset.getRetiredAt());
            copyLinkedDetails(asset, extra);
            assetRepository.saveAndFlush(extra);
            auditService.record(
                    actor,
                    "CREATE_ASSET",
                    "ASSET",
                    extra.getId(),
                    extra.getAssetTag() + " " + extra.getCategory()
            );
        }
    }

    private List<BundledAsset> bundledAssets(AssetRequest request, String tag) {
        if (request.category() != AssetCategory.COMPUTER) {
            return List.of();
        }
        boolean monitor = Boolean.TRUE.equals(request.includeMonitor())
                && (request.specification() == null || request.specification().formFactor() != FormFactor.AIO);
        List<BundledAsset> bundled = new ArrayList<>();
        if (Boolean.TRUE.equals(request.includeMouse())) {
            bundled.add(new BundledAsset(tag + "-M", AssetCategory.MOUSE, "Mouse"));
        }
        if (Boolean.TRUE.equals(request.includeKeyboard())) {
            bundled.add(new BundledAsset(tag + "-K", AssetCategory.KEYBOARD, "Keyboard"));
        }
        if (monitor) {
            bundled.add(new BundledAsset(tag + "-MON", AssetCategory.MONITOR, "Monitor"));
        }
        for (BundledAsset item : bundled) {
            if (item.tag().length() > 60) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "That asset tag is too long to add " + item.tag());
            }
        }
        return bundled;
    }

    private record BundledAsset(String tag, AssetCategory category, String description) {
    }

    private void ensureTagAvailable(String tag, UUID ignoreId) {
        assetRepository.findByAssetTagIgnoreCase(tag).ifPresent(found -> {
            if (ignoreId == null || !found.getId().equals(ignoreId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Asset tag " + tag + " is already in use");
            }
        });
    }

    private Map<UUID, AssetAssignment> custodians(List<Asset> assets) {
        if (assets.isEmpty()) {
            return Map.of();
        }
        Map<UUID, AssetAssignment> custodians = new HashMap<>();
        for (AssetAssignment assignment : assignmentRepository.findActiveForAssets(
                assets.stream().map(Asset::getId).toList())) {
            custodians.put(assignment.getAsset().getId(), assignment);
        }
        return custodians;
    }

    private static AssetResponse toResponse(Asset asset, AssetAssignment custodian) {
        if (custodian == null) {
            return AssetResponse.from(asset, null, null, null);
        }
        return AssetResponse.from(
                asset,
                custodian.getPersonnel().getId(),
                custodian.getPersonnel().getName(),
                custodian.getPersonnel().getEmployeeNo()
        );
    }

    private static Specification<Asset> filter(
            String query,
            UUID departmentId,
            AssetCategory category,
            AssetStatus status
    ) {
        return (root, criteria, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            String term = Texts.trimToNull(query);
            if (term != null) {
                String like = "%" + term.toLowerCase(Locale.ROOT) + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("assetTag")), like),
                        builder.like(builder.lower(root.get("description")), like),
                        builder.like(builder.lower(root.get("serialNumber")), like)
                ));
            }
            if (departmentId != null) {
                predicates.add(builder.equal(root.get("department").get("id"), departmentId));
            }
            if (category != null) {
                predicates.add(builder.equal(root.get("category"), category));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
