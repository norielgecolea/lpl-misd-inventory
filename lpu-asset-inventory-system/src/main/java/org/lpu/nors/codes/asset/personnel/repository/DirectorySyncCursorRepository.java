package org.lpu.nors.codes.asset.personnel.repository;

import org.lpu.nors.codes.asset.personnel.model.DirectorySyncCursor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DirectorySyncCursorRepository extends JpaRepository<DirectorySyncCursor, String> {
}
