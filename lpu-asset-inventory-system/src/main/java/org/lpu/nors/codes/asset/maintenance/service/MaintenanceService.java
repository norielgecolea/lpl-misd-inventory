package org.lpu.nors.codes.asset.maintenance.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.identity.model.UserAccount;
import org.lpu.nors.codes.asset.identity.repository.UserAccountRepository;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.service.AssetService;
import org.lpu.nors.codes.asset.maintenance.dto.MaintenanceDtos.MaintenanceRequest;
import org.lpu.nors.codes.asset.maintenance.dto.MaintenanceDtos.MaintenanceResponse;
import org.lpu.nors.codes.asset.maintenance.dto.MaintenanceDtos.MaintenanceUpdateRequest;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceRecord;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceStatus;
import org.lpu.nors.codes.asset.maintenance.repository.MaintenanceRecordRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MaintenanceService {

    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final AssetService assetService;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;

    public MaintenanceService(
            MaintenanceRecordRepository maintenanceRecordRepository,
            AssetService assetService,
            UserAccountRepository userAccountRepository,
            AuditService auditService
    ) {
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.assetService = assetService;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> list() {
        return maintenanceRecordRepository.findAllDetailed().stream().map(MaintenanceResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<MaintenanceResponse> forAsset(UUID assetId) {
        assetService.require(assetId);
        return maintenanceRecordRepository.findForAsset(assetId).stream().map(MaintenanceResponse::from).toList();
    }

    @Transactional
    public MaintenanceResponse open(MaintenanceRequest request, AuthenticatedUser actor) {
        Asset asset = assetService.require(request.assetId());
        if (asset.getStatus() == AssetStatus.DISPOSED || asset.getStatus() == AssetStatus.PENDING_DISPOSAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset cannot go into maintenance");
        }
        if (maintenanceRecordRepository.findFirstByAsset_IdAndStatusNot(asset.getId(), MaintenanceStatus.COMPLETED).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This asset already has an open maintenance record");
        }
        UserAccount opener = requireUser(actor.getId());
        MaintenanceRecord record = new MaintenanceRecord();
        record.setAsset(asset);
        record.setKind(request.kind());
        record.setStatus(MaintenanceStatus.OPEN);
        record.setPreviousStatus(asset.getStatus() == AssetStatus.IN_REPAIR ? AssetStatus.IN_SERVICE : asset.getStatus());
        record.setSummary(request.summary().trim());
        record.setVendor(Texts.trimToNull(request.vendor()));
        record.setCost(request.cost());
        record.setNotes(Texts.trimToNull(request.notes()));
        record.setOpenedAt(Instant.now());
        record.setOpenedBy(opener);
        maintenanceRecordRepository.save(record);
        assetService.restoreStatus(asset, AssetStatus.IN_REPAIR, actor, "MAINTENANCE_OPENED", record.getSummary());
        auditService.record(actor, "OPEN_MAINTENANCE", "ASSET", asset.getId(), asset.getAssetTag());
        return MaintenanceResponse.from(record);
    }

    @Transactional
    public MaintenanceResponse update(UUID id, MaintenanceUpdateRequest request, AuthenticatedUser actor) {
        MaintenanceRecord record = require(id);
        if (record.getStatus() == MaintenanceStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Completed maintenance cannot be changed");
        }
        if (request.vendor() != null) {
            record.setVendor(Texts.trimToNull(request.vendor()));
        }
        if (request.cost() != null) {
            record.setCost(request.cost());
        }
        if (request.notes() != null) {
            record.setNotes(Texts.trimToNull(request.notes()));
        }
        if (request.status() == MaintenanceStatus.IN_PROGRESS) {
            record.setStatus(MaintenanceStatus.IN_PROGRESS);
        }
        if (request.status() == MaintenanceStatus.COMPLETED) {
            return close(record, actor);
        }
        maintenanceRecordRepository.save(record);
        auditService.record(actor, "UPDATE_MAINTENANCE", "ASSET", record.getAsset().getId(), record.getAsset().getAssetTag());
        return MaintenanceResponse.from(record);
    }

    private MaintenanceResponse close(MaintenanceRecord record, AuthenticatedUser actor) {
        record.setStatus(MaintenanceStatus.COMPLETED);
        record.setClosedAt(Instant.now());
        record.setClosedBy(requireUser(actor.getId()));
        maintenanceRecordRepository.save(record);
        AssetStatus restored = record.getPreviousStatus() == null ? AssetStatus.IN_SERVICE : record.getPreviousStatus();
        assetService.restoreStatus(record.getAsset(), restored, actor, "MAINTENANCE_CLOSED", record.getSummary());
        auditService.record(actor, "CLOSE_MAINTENANCE", "ASSET", record.getAsset().getId(), record.getAsset().getAssetTag());
        return MaintenanceResponse.from(record);
    }

    private MaintenanceRecord require(UUID id) {
        return maintenanceRecordRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Maintenance record was not found"));
    }

    private UserAccount requireUser(UUID id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }
}
