package org.lpu.nors.codes.asset.inventory.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.inventory.model.AssetType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetTypeRepository extends JpaRepository<AssetType, UUID> {

    Optional<AssetType> findByCodeIgnoreCase(String code);

    List<AssetType> findAllByOrderByNameAsc();

    boolean existsByCodeIgnoreCase(String code);
}
