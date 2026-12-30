package org.lpu.nors.codes.asset.inventory.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.inventory.model.Asset;
import org.lpu.nors.codes.asset.inventory.model.AssetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetRepository extends JpaRepository<Asset, UUID>, JpaSpecificationExecutor<Asset> {

    Optional<Asset> findByAssetTagIgnoreCase(String assetTag);

    List<Asset> findBySerialNumberIgnoreCase(String serialNumber);

    @Query("select a.assetTag from Asset a")
    List<String> findAllAssetTags();

    long countByStatus(AssetStatus status);

    @Query("select a.category, count(a) from Asset a where a.status <> :disposed group by a.category")
    java.util.List<Object[]> countByCategory(@Param("disposed") AssetStatus disposed);

    @Query("""
            select a.assetType.code, a.assetType.name, count(a)
            from Asset a
            where a.status <> :disposed
            group by a.assetType.code, a.assetType.name
            order by a.assetType.name
            """)
    java.util.List<Object[]> countByType(@Param("disposed") AssetStatus disposed);

    @Query("""
            select a.department.id, a.department.name, count(a)
            from Asset a
            where a.status <> :disposed
            group by a.department.id, a.department.name
            order by a.department.name
            """)
    java.util.List<Object[]> countByDepartment(@Param("disposed") AssetStatus disposed);

    @Query("""
            select a.location.id, a.location.building, a.location.room, count(a)
            from Asset a
            where a.status <> :disposed and a.location is not null
            group by a.location.id, a.location.building, a.location.room
            order by a.location.building, a.location.room
            """)
    java.util.List<Object[]> countByLocation(@Param("disposed") AssetStatus disposed);

    @Query("""
            select a from Asset a
            join fetch a.department
            join fetch a.assetType
            left join fetch a.location
            where a.status <> :disposed
            """)
    List<Asset> findActiveInventory(@Param("disposed") AssetStatus disposed);

    @Query("""
            select a from Asset a
            join fetch a.department
            join fetch a.assetType
            where a.acquiredOn is not null
              and a.status <> :disposed
              and a.acquiredOn <= :purchasedOnOrBefore
            order by a.acquiredOn asc, a.assetTag asc
            """)
    List<Asset> findNearingEndOfLife(
            @Param("disposed") AssetStatus disposed,
            @Param("purchasedOnOrBefore") LocalDate purchasedOnOrBefore
    );

    @Query("""
            select a from Asset a
            join fetch a.department
            join fetch a.assetType
            left join fetch a.location
            order by a.assetTag
            """)
    List<Asset> findAllForReport();
}
