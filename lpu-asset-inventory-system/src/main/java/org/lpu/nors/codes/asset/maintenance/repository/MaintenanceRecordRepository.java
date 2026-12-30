package org.lpu.nors.codes.asset.maintenance.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceRecord;
import org.lpu.nors.codes.asset.maintenance.model.MaintenanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, UUID> {

    @Query("""
            select m from MaintenanceRecord m
            join fetch m.asset
            join fetch m.openedBy
            left join fetch m.closedBy
            order by m.openedAt desc
            """)
    List<MaintenanceRecord> findAllDetailed();

    @Query("""
            select m from MaintenanceRecord m
            join fetch m.asset
            join fetch m.openedBy
            left join fetch m.closedBy
            where m.asset.id = :assetId
            order by m.openedAt desc
            """)
    List<MaintenanceRecord> findForAsset(@Param("assetId") UUID assetId);

    Optional<MaintenanceRecord> findFirstByAsset_IdAndStatusNot(UUID assetId, MaintenanceStatus status);

    long countByStatusNot(MaintenanceStatus status);
}
