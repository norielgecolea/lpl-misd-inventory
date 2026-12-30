package org.lpu.nors.codes.asset.location.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.lpu.nors.codes.asset.location.model.Location;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, UUID> {

    List<Location> findAllByOrderByBuildingAscRoomAsc();

    Optional<Location> findByBuildingIgnoreCaseAndRoomIgnoreCase(String building, String room);
}
