package org.lpu.nors.codes.asset.disposal.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.disposal.model.DisposalRequest;
import org.lpu.nors.codes.asset.disposal.model.DisposalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DisposalRequestRepository extends JpaRepository<DisposalRequest, UUID> {

    @Query("""
            select d from DisposalRequest d
            join fetch d.asset
            join fetch d.requestedBy
            left join fetch d.reviewedBy
            order by d.requestedAt desc
            """)
    List<DisposalRequest> findAllDetailed();

    @Query("""
            select d from DisposalRequest d
            join fetch d.asset
            join fetch d.requestedBy
            left join fetch d.reviewedBy
            where d.asset.id = :assetId
            order by d.requestedAt desc
            """)
    List<DisposalRequest> findForAsset(@Param("assetId") UUID assetId);

    Optional<DisposalRequest> findFirstByAsset_IdAndStatusIn(UUID assetId, Collection<DisposalStatus> statuses);

    long countByStatus(DisposalStatus status);
}
