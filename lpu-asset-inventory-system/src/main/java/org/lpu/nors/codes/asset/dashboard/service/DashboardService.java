package org.lpu.nors.codes.asset.dashboard.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.repository.AssetAssignmentRepository;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse.CountItem;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse.EndOfLifeItem;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse.WarrantyItem;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
import org.lpu.nors.codes.asset.inventory.service.EndOfLife;
import org.lpu.nors.codes.asset.location.repository.LocationRepository;
import org.lpu.nors.codes.asset.organization.repository.DepartmentRepository;
import org.lpu.nors.codes.asset.personnel.repository.PersonnelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final AssetRepository assetRepository;
    private final AssetAssignmentRepository assignmentRepository;
    private final PersonnelRepository personnelRepository;
    private final DepartmentRepository departmentRepository;
    private final LocationRepository locationRepository;

    public DashboardService(
            AssetRepository assetRepository,
            AssetAssignmentRepository assignmentRepository,
            PersonnelRepository personnelRepository,
            DepartmentRepository departmentRepository,
            LocationRepository locationRepository
    ) {
        this.assetRepository = assetRepository;
        this.assignmentRepository = assignmentRepository;
        this.personnelRepository = personnelRepository;
        this.departmentRepository = departmentRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        long total = assetRepository.count();
        long disposed = assetRepository.countByStatus(AssetStatus.DISPOSED);
        long inService = assetRepository.countByStatus(AssetStatus.IN_SERVICE);
        long inStock = assetRepository.countByStatus(AssetStatus.IN_STOCK);
        long inRepair = assetRepository.countByStatus(AssetStatus.IN_REPAIR);
        long pendingDisposal = assetRepository.countByStatus(AssetStatus.PENDING_DISPOSAL);
        long lost = assetRepository.countByStatus(AssetStatus.LOST);
        long assigned = assignmentRepository.countByReleasedAtIsNull();
        long unassigned = Math.max(0, total - disposed - assigned);
        List<CountItem> byType = assetRepository.countByType(AssetStatus.DISPOSED).stream()
                .map(row -> new CountItem((String) row[0], (String) row[1], ((Number) row[2]).longValue()))
                .toList();
        List<CountItem> byDepartment = assetRepository.countByDepartment(AssetStatus.DISPOSED).stream()
                .map(row -> new CountItem(
                        ((UUID) row[0]).toString(),
                        (String) row[1],
                        ((Number) row[2]).longValue()
                ))
                .toList();
        List<CountItem> byLocation = assetRepository.countByLocation(AssetStatus.DISPOSED).stream()
                .map(row -> new CountItem(
                        ((UUID) row[0]).toString(),
                        row[1] + " / " + row[2],
                        ((Number) row[3]).longValue()
                ))
                .toList();
        LocalDate today = LocalDate.now();
        List<Asset> active = assetRepository.findActiveInventory(AssetStatus.DISPOSED);
        List<EndOfLifeItem> nearingEndOfLife = active.stream()
                .map(asset -> {
                    LocalDate endOfLife = EndOfLife.date(asset);
                    if (endOfLife == null || endOfLife.isAfter(today.plusYears(1))) {
                        return null;
                    }
                    return new EndOfLifeItem(
                            asset.getId(),
                            asset.getAssetTag(),
                            asset.getDescription(),
                            asset.getDepartment().getName(),
                            asset.getAcquiredOn(),
                            endOfLife,
                            !endOfLife.isAfter(today)
                    );
                })
                .filter(item -> item != null)
                .toList();
        List<WarrantyItem> warrantyExpiring = active.stream()
                .filter(asset -> asset.getWarrantyEnd() != null && !asset.getWarrantyEnd().isAfter(today.plusDays(90)))
                .map(asset -> new WarrantyItem(
                        asset.getId(),
                        asset.getAssetTag(),
                        asset.getDescription(),
                        asset.getDepartment().getName(),
                        asset.getWarrantyEnd(),
                        asset.getWarrantyEnd().isBefore(today)
                ))
                .toList();
        return new DashboardResponse(
                total,
                inService,
                inStock,
                inStock,
                inRepair,
                pendingDisposal,
                disposed,
                disposed,
                lost,
                assigned,
                unassigned,
                personnelRepository.count(),
                departmentRepository.count(),
                locationRepository.count(),
                byType,
                byType,
                byDepartment,
                byLocation,
                nearingEndOfLife,
                warrantyExpiring
        );
    }
}
