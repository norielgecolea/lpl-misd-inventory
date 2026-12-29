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

    long countByStatus(AssetStatus status);

    @Query("select a.category, count(a) from Asset a where a.status <> :retired group by a.category")
    java.util.List<Object[]> countByCategory(@Param("retired") AssetStatus retired);

    @Query("""
            select a.department.id, a.department.name, count(a)
            from Asset a
            where a.status <> :retired
            group by a.department.id, a.department.name
            order by a.department.name
            """)
    java.util.List<Object[]> countByDepartment(@Param("retired") AssetStatus retired);

    @Query("""
            select a from Asset a
            join fetch a.department
            where a.acquiredOn is not null
              and a.status <> :retired
              and a.acquiredOn <= :purchasedOnOrBefore
            order by a.acquiredOn asc, a.assetTag asc
            """)
    List<Asset> findNearingEndOfLife(
            @Param("retired") AssetStatus retired,
            @Param("purchasedOnOrBefore") LocalDate purchasedOnOrBefore
    );
}
