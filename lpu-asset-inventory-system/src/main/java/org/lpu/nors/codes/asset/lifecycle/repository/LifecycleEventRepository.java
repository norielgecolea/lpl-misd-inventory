package org.lpu.nors.codes.asset.lifecycle.repository;

import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.lifecycle.model.LifecycleEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LifecycleEventRepository extends JpaRepository<LifecycleEvent, UUID> {

    @Query("""
            select e from LifecycleEvent e
            left join fetch e.actor
            where e.asset.id = :assetId
            order by e.occurredAt desc
            """)
    List<LifecycleEvent> findForAsset(@Param("assetId") UUID assetId);
}
