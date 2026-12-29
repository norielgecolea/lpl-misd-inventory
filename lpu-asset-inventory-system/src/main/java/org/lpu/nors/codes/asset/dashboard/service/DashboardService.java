package org.lpu.nors.codes.asset.dashboard.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.repository.AssetAssignmentRepository;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse.CountItem;
import org.lpu.nors.codes.asset.dashboard.dto.DashboardResponse.EndOfLifeItem;
import org.lpu.nors.codes.asset.inventory.model.AssetCategory;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.lpu.nors.codes.asset.inventory.repository.AssetRepository;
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

    public DashboardService(
            AssetRepository assetRepository,
            AssetAssignmentRepository assignmentRepository,
            PersonnelRepository personnelRepository,
            DepartmentRepository departmentRepository
    ) {
        this.assetRepository = assetRepository;
        this.assignmentRepository = assignmentRepository;
        this.personnelRepository = personnelRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        long total = assetRepository.count();
        long retired = assetRepository.countByStatus(AssetStatus.RETIRED);
        long inService = assetRepository.countByStatus(AssetStatus.IN_SERVICE);
        long inStorage = assetRepository.countByStatus(AssetStatus.IN_STORAGE);
        long assigned = assignmentRepository.countByReleasedAtIsNull();
        long unassigned = Math.max(0, total - retired - assigned);
        List<CountItem> byCategory = assetRepository.countByCategory(AssetStatus.RETIRED).stream()
                .map(row -> {
                    AssetCategory category = (AssetCategory) row[0];
                    return new CountItem(category.name(), category.name(), ((Number) row[1]).longValue());
                })
                .toList();
        List<CountItem> byDepartment = assetRepository.countByDepartment(AssetStatus.RETIRED).stream()
                .map(row -> new CountItem(
                        ((UUID) row[0]).toString(),
                        (String) row[1],
                        ((Number) row[2]).longValue()
                ))
                .toList();
        LocalDate today = LocalDate.now();
        LocalDate purchasedOnOrBefore = today.minusYears(4);
        List<EndOfLifeItem> nearingEndOfLife = assetRepository
                .findNearingEndOfLife(AssetStatus.RETIRED, purchasedOnOrBefore)
                .stream()
                .map(asset -> {
                    LocalDate endOfLife = asset.getAcquiredOn().plusYears(5);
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
                .toList();
        return new DashboardResponse(
                total,
                inService,
                inStorage,
                retired,
                assigned,
                unassigned,
                personnelRepository.count(),
                departmentRepository.count(),
                byCategory,
                byDepartment,
                nearingEndOfLife
        );
    }
}
