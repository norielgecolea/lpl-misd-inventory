package org.lpu.nors.codes.asset.assignment.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.assignment.model.AssetAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetAssignmentRepository extends JpaRepository<AssetAssignment, UUID> {

    Optional<AssetAssignment> findByAsset_IdAndReleasedAtIsNull(UUID assetId);

    boolean existsByAsset_Id(UUID assetId);

    List<AssetAssignment> findByPersonnel_IdAndReleasedAtIsNull(UUID personnelId);

    @Query("""
            select a from AssetAssignment a
            join fetch a.asset
            join fetch a.personnel
            where a.releasedAt is null and a.personnel.id = :personnelId
            order by a.asset.assetTag asc
            """)
    List<AssetAssignment> findOpenForPersonnel(@Param("personnelId") UUID personnelId);

    @Query("""
            select a from AssetAssignment a
            join fetch a.asset
            join fetch a.personnel person
            join fetch person.department department
            where a.releasedAt is null and department.id = :departmentId
            order by person.name asc, a.asset.assetTag asc
            """)
    List<AssetAssignment> findOpenForDepartment(@Param("departmentId") UUID departmentId);

    long countByReleasedAtIsNull();

    @Query("""
            select a from AssetAssignment a
            join fetch a.personnel
            where a.releasedAt is null and a.asset.id in :assetIds
            """)
    List<AssetAssignment> findActiveForAssets(@Param("assetIds") Collection<UUID> assetIds);

    @Query("""
            select a from AssetAssignment a
            join fetch a.personnel
            join fetch a.assignedBy
            left join fetch a.releasedBy
            where a.asset.id = :assetId
            order by a.assignedAt desc
            """)
    List<AssetAssignment> findHistory(@Param("assetId") UUID assetId);
}
