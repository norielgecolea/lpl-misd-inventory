package org.lpu.nors.codes.asset.inventory.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import org.lpu.nors.codes.asset.identity.model.Role;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.AssetRequest;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.AssetResponse;
import org.lpu.nors.codes.asset.inventory.dto.AssetDtos.ComputerSpecificationRequest;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.inventory.model.AssetGroup;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.model.AssetType;
import org.lpu.nors.codes.asset.inventory.model.ComputerSpecification;
import org.lpu.nors.codes.asset.inventory.model.FormFactor;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.lifecycle.service.LifecycleService;
import org.lpu.nors.codes.asset.location.service.LocationService;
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
    private final LocationService locationService;
    private final AssetTypeService assetTypeService;
    private final LifecycleService lifecycleService;
    private final AuditService auditService;
    private final RecommendationRepository recommendationRepository;
    private final EntityManager entityManager;

    public AssetService(
            AssetRepository assetRepository,
            AssetAssignmentRepository assignmentRepository,
            AssignmentService assignmentService,
            DepartmentService departmentService,
            LocationService locationService,
            AssetTypeService assetTypeService,
            LifecycleService lifecycleService,
            AuditService auditService,
            RecommendationRepository recommendationRepository,
            EntityManager entityManager
    ) {
        this.assetRepository = assetRepository;
        this.assignmentRepository = assignmentRepository;
        this.assignmentService = assignmentService;
        this.departmentService = departmentService;
        this.locationService = locationService;
        this.assetTypeService = assetTypeService;
        this.lifecycleService = lifecycleService;
        this.auditService = auditService;
        this.recommendationRepository = recommendationRepository;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public PageResponse<AssetResponse> list(
            String query,
            UUID departmentId,
            UUID locationId,
            AssetCategory category,
            AssetGroup assetGroup,
            AssetStatus status,
            Boolean assigned,
            Integer warrantyWithinDays,
            Integer eolWithinDays,
            int page,
            int size
    ) {
        int pageSize = Math.min(Math.max(size, 1), 500);
        int pageIndex = Math.max(page, 0);
        var result = assetRepository.findAll(
                filter(query, departmentId, locationId, category, assetGroup, status, warrantyWithinDays, eolWithinDays),
                PageRequest.of(pageIndex, pageSize, Sort.by("assetTag").ascending())
        );
        Map<UUID, AssetAssignment> custodians = custodians(result.getContent());
        List<AssetResponse> records = result.getContent().stream()
                .filter(asset -> assigned == null
                        || assigned == custodians.containsKey(asset.getId()))
                .map(asset -> toResponse(asset, custodians.get(asset.getId())))
                .toList();
        long total = assigned == null ? result.getTotalElements() : records.size();
        return new PageResponse<>(records, total, pageIndex * pageSize, pageSize);
    }

    @Transactional(readOnly = true)
    public AssetResponse get(UUID id) {
        Asset asset = require(id);
        AssetAssignment custodian = assignmentRepository.findByAsset_IdAndReleasedAtIsNull(id).orElse(null);
        return toResponse(asset, custodian);
    }

    @Transactional(readOnly = true)
    public AssetResponse lookup(String code) {
        String value = code == null ? "" : code.trim();
        if (value.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scan or enter an asset tag or serial number");
        }
        Optional<Asset> byTag = assetRepository.findByAssetTagIgnoreCase(value);
        if (byTag.isPresent()) {
            return get(byTag.get().getId());
        }
        List<Asset> bySerial = assetRepository.findBySerialNumberIgnoreCase(value);
        if (bySerial.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No asset matches that barcode");
        }
        Asset match = bySerial.stream()
                .filter(asset -> {
                    String tag = asset.getAssetTag();
                    return !tag.endsWith("-M") && !tag.endsWith("-K") && !tag.endsWith("-MON");
                })
                .findFirst()
                .orElse(bySerial.getFirst());
        return get(match.getId());
    }

    @Transactional(readOnly = true)
    public String nextTag() {
        String year = String.format("%02d", LocalDate.now(ZoneId.of("Asia/Manila")).getYear() % 100);
        Pattern pattern = Pattern.compile("^" + year + "-(\\d+)$");
        int max = 0;
        int width = 4;
        for (String tag : assetRepository.findAllAssetTags()) {
            Matcher matcher = pattern.matcher(tag);
            if (!matcher.matches()) {
                continue;
            }
            String digits = matcher.group(1);
            width = Math.max(width, digits.length());
            max = Math.max(max, Integer.parseInt(digits));
        }
        return year + "-" + String.format("%0" + width + "d", max + 1);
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
        lifecycleService.record(asset, actor, "REGISTERED", null, asset.getStatus(), tag + " " + asset.getCategory());
        auditService.record(actor, "CREATE_ASSET", "ASSET", asset.getId(), tag + " " + asset.getCategory());
        saveBundled(asset, bundled, actor);
        return toResponse(asset, null);
    }

    @Transactional
    public AssetResponse update(UUID id, AssetRequest request, AuthenticatedUser actor) {
        Asset asset = require(id);
        String previousTag = asset.getAssetTag();
        AssetStatus previousStatus = asset.getStatus();
        String tag = request.assetTag().trim();
        ensureTagAvailable(tag, asset.getId());
        boolean restoring = asset.getStatus() == AssetStatus.DISPOSED && request.status() != AssetStatus.DISPOSED;
        if (restoring) {
            requireAdministrator(actor);
        }
        if (asset.getStatus() == AssetStatus.PENDING_DISPOSAL && request.status() != AssetStatus.PENDING_DISPOSAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Review the disposal request before changing this asset");
        }
        if (request.status() == AssetStatus.IN_REPAIR && asset.getStatus() != AssetStatus.IN_REPAIR) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Open a maintenance record to send an asset for repair");
        }
        if (request.status() == AssetStatus.PENDING_DISPOSAL && asset.getStatus() != AssetStatus.PENDING_DISPOSAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Request disposal instead of editing the status");
        }
        boolean disposing = request.status() == AssetStatus.DISPOSED && asset.getStatus() != AssetStatus.DISPOSED;
        if (disposing) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Complete a disposal request to dispose of an asset");
        }
        apply(asset, request, false);
        assetRepository.saveAndFlush(asset);
        String action = restoring ? "UNRETIRE_ASSET" : "UPDATE_ASSET";
        if (previousStatus != asset.getStatus()) {
            lifecycleService.record(asset, actor, restoring ? "RESTORED" : "STATUS_CHANGED",
                    previousStatus, asset.getStatus(), asset.getAssetTag());
        } else {
            lifecycleService.record(asset, actor, "UPDATED", previousStatus, asset.getStatus(), asset.getAssetTag());
        }
        auditService.record(actor, action, "ASSET", asset.getId(), asset.getAssetTag());
        syncPeripherals(asset, previousTag, request, actor);
        AssetAssignment custodian = assignmentRepository.findByAsset_IdAndReleasedAtIsNull(id).orElse(null);
        return toResponse(asset, custodian);
    }

    @Transactional
    public AssetResponse unretire(UUID id, AssetStatus status, AuthenticatedUser actor) {
        requireAdministrator(actor);
        Asset asset = require(id);
        if (asset.getStatus() != AssetStatus.DISPOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset is not disposed");
        }
        AssetStatus restored = status == null || status == AssetStatus.DISPOSED || status == AssetStatus.IN_REPAIR
                || status == AssetStatus.PENDING_DISPOSAL
                ? AssetStatus.IN_STOCK
                : status;
        AssetStatus previous = asset.getStatus();
        asset.setStatus(restored);
        asset.setRetiredAt(null);
        assetRepository.save(asset);
        lifecycleService.record(asset, actor, "RESTORED", previous, restored, asset.getAssetTag());
        auditService.record(actor, "UNRETIRE_ASSET", "ASSET", asset.getId(), asset.getAssetTag() + " -> " + restored);
        return toResponse(asset, null);
    }

    @Transactional
    public void markPendingDisposal(Asset asset, AuthenticatedUser actor, String reason) {
        if (asset.getStatus() == AssetStatus.DISPOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset is already disposed");
        }
        AssetStatus previous = asset.getStatus();
        asset.setStatus(AssetStatus.PENDING_DISPOSAL);
        assetRepository.save(asset);
        lifecycleService.record(asset, actor, "DISPOSAL_REQUESTED", previous, AssetStatus.PENDING_DISPOSAL, reason);
    }

    @Transactional
    public void markDisposed(Asset asset, AuthenticatedUser actor, String reason) {
        if (asset.getStatus() == AssetStatus.DISPOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset is already disposed");
        }
        assignmentService.releaseActiveForAsset(asset, actor, reason == null ? "Asset disposed" : reason);
        AssetStatus previous = asset.getStatus();
        asset.setStatus(AssetStatus.DISPOSED);
        asset.setRetiredAt(Instant.now());
        assetRepository.save(asset);
        lifecycleService.record(asset, actor, "DISPOSED", previous, AssetStatus.DISPOSED, reason);
        auditService.record(actor, "DISPOSE_ASSET", "ASSET", asset.getId(), asset.getAssetTag());
    }

    @Transactional
    public void restoreStatus(Asset asset, AssetStatus status, AuthenticatedUser actor, String eventType, String details) {
        AssetStatus previous = asset.getStatus();
        asset.setStatus(status);
        if (status != AssetStatus.DISPOSED) {
            asset.setRetiredAt(null);
        }
        assetRepository.save(asset);
        lifecycleService.record(asset, actor, eventType, previous, status, details);
    }

    public Asset require(UUID id) {
        return assetRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset was not found"));
    }

    private static void requireAdministrator(AuthenticatedUser actor) {
        if (actor.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only a super administrator can restore a disposed asset");
        }
    }

    private void apply(Asset asset, AssetRequest request, boolean creating) {
        AssetCategory previous = asset.getCategory();
        asset.setAssetTag(request.assetTag().trim());
        asset.setDescription(request.description().trim());
        asset.setBrand(Texts.trimToNull(request.brand()));
        asset.setModel(Texts.trimToNull(request.model()));
        asset.setSerialNumber(Texts.trimToNull(request.serialNumber()));
        asset.setDepartment(departmentService.requireActive(request.departmentId()));
        asset.setLocation(locationService.requireActive(request.locationId()));
        asset.setAcquiredOn(request.acquiredOn());
        asset.setNotes(Texts.trimToNull(request.notes()));
        asset.setVendor(Texts.trimToNull(request.vendor()));
        asset.setPurchaseOrder(Texts.trimToNull(request.purchaseOrder()));
        asset.setPurchaseCost(request.purchaseCost());
        asset.setWarrantyStart(request.warrantyStart());
        asset.setWarrantyEnd(request.warrantyEnd());
        if (request.warrantyStart() != null && request.warrantyEnd() != null
                && request.warrantyEnd().isBefore(request.warrantyStart())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Warranty end cannot be before warranty start");
        }
        asset.setUsefulLifeYears(request.usefulLifeYears());
        asset.setEolOn(request.eolOn());
        asset.setCondition(request.condition());
        asset.setTechnicalDetails(sanitizeDetails(request.technicalDetails()));

        AssetType type = assetTypeService.requireForCategory(request.category());
        asset.setAssetType(type);

        if (!creating && previous == AssetCategory.COMPUTER && request.category() != AssetCategory.COMPUTER
                && asset.getSpecification() != null) {
            asset.setSpecification(null);
            asset.setCategory(request.category());
            assetRepository.saveAndFlush(asset);
        } else {
            asset.setCategory(request.category());
        }

        AssetStatus status = request.status() == null ? AssetStatus.IN_STOCK : request.status();
        if (creating && (status == AssetStatus.DISPOSED || status == AssetStatus.IN_REPAIR
                || status == AssetStatus.PENDING_DISPOSAL)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Register the asset in stock or in service");
        }
        if (status == AssetStatus.DISPOSED) {
            if (creating) {
                asset.setStatus(AssetStatus.DISPOSED);
                asset.setRetiredAt(Instant.now());
            } else if (asset.getStatus() == AssetStatus.DISPOSED) {
                asset.setStatus(AssetStatus.DISPOSED);
            }
        } else {
            asset.setStatus(status);
            asset.setRetiredAt(null);
        }
        applySpecification(asset, request.specification());
    }

    private static Map<String, String> sanitizeDetails(Map<String, String> details) {
        Map<String, String> clean = new HashMap<>();
        if (details == null) {
            return clean;
        }
        details.forEach((key, value) -> {
            String name = Texts.trimToNull(key);
            String text = Texts.trimToNull(value);
            if (name != null && text != null) {
                clean.put(name, text);
            }
        });
        return clean;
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
        entityManager.createNativeQuery("delete from asset_lifecycle_events where asset_id = :id")
                .setParameter("id", peripheral.getId())
                .executeUpdate();
        entityManager.createNativeQuery("delete from notifications where asset_id = :id")
                .setParameter("id", peripheral.getId())
                .executeUpdate();
        auditService.record(actor, "DELETE_ASSET", "ASSET", peripheral.getId(), peripheral.getAssetTag());
        assetRepository.delete(peripheral);
        assetRepository.flush();
    }

    private static void copyLinkedDetails(Asset mother, Asset peripheral) {
        peripheral.setBrand(mother.getBrand());
        peripheral.setModel(mother.getModel());
        peripheral.setSerialNumber(mother.getSerialNumber());
        peripheral.setAcquiredOn(mother.getAcquiredOn());
        peripheral.setDepartment(mother.getDepartment());
        peripheral.setLocation(mother.getLocation());
        peripheral.setVendor(mother.getVendor());
        peripheral.setPurchaseOrder(mother.getPurchaseOrder());
        peripheral.setWarrantyStart(mother.getWarrantyStart());
        peripheral.setWarrantyEnd(mother.getWarrantyEnd());
    }

    private void saveBundled(Asset asset, List<BundledAsset> bundled, AuthenticatedUser actor) {
        for (BundledAsset item : bundled) {
            Asset extra = new Asset();
            extra.setAssetTag(item.tag());
            extra.setCategory(item.category());
            extra.setAssetType(assetTypeService.requireForCategory(item.category()));
            extra.setDescription(item.description());
            extra.setDepartment(asset.getDepartment());
            extra.setLocation(asset.getLocation());
            extra.setStatus(asset.getStatus());
            extra.setRetiredAt(asset.getRetiredAt());
            extra.setTechnicalDetails(new HashMap<>());
            copyLinkedDetails(asset, extra);
            assetRepository.saveAndFlush(extra);
            lifecycleService.record(extra, actor, "REGISTERED", null, extra.getStatus(), extra.getAssetTag());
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

    static AssetResponse toResponse(Asset asset, AssetAssignment custodian) {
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

    private Specification<Asset> filter(
            String query,
            UUID departmentId,
            UUID locationId,
            AssetCategory category,
            AssetGroup assetGroup,
            AssetStatus status,
            Integer warrantyWithinDays,
            Integer eolWithinDays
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
            if (locationId != null) {
                predicates.add(builder.equal(root.get("location").get("id"), locationId));
            }
            if (category != null) {
                predicates.add(builder.equal(root.get("category"), category));
            }
            if (assetGroup != null) {
                predicates.add(builder.equal(root.get("assetType").get("assetGroup"), assetGroup));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            LocalDate today = LocalDate.now();
            if (warrantyWithinDays != null) {
                predicates.add(builder.isNotNull(root.get("warrantyEnd")));
                predicates.add(builder.lessThanOrEqualTo(root.get("warrantyEnd"), today.plusDays(warrantyWithinDays)));
            }
            if (eolWithinDays != null) {
                predicates.add(builder.or(
                        builder.and(
                                builder.isNotNull(root.get("eolOn")),
                                builder.lessThanOrEqualTo(root.get("eolOn"), today.plusDays(eolWithinDays))
                        ),
                        builder.and(
                                builder.isNull(root.get("eolOn")),
                                builder.isNotNull(root.get("acquiredOn")),
                                builder.lessThanOrEqualTo(root.get("acquiredOn"), today.minusYears(4))
                        )
                ));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
