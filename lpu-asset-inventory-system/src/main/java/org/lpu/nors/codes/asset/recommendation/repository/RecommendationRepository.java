package org.lpu.nors.codes.asset.recommendation.repository;

import java.util.UUID;
import org.lpu.nors.codes.asset.recommendation.model.Recommendation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecommendationRepository extends JpaRepository<Recommendation, UUID> {

    Page<Recommendation> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("select count(line) > 0 from RecommendationLine line where line.asset.id = :assetId")
    boolean assetIsRecommended(@Param("assetId") UUID assetId);
}
