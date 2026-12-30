package org.lpu.nors.codes.asset.location.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.lpu.nors.codes.asset.location.model.Location;

public final class LocationDtos {

    private LocationDtos() {
    }

    public record LocationRequest(
            @NotBlank @Size(max = 120) String building,
            @NotBlank @Size(max = 80) String room,
            @Size(max = 500) String notes,
            boolean active
    ) {
    }

    public record LocationResponse(
            UUID id,
            String building,
            String room,
            String notes,
            boolean active,
            String label
    ) {
        public static LocationResponse from(Location location) {
            return new LocationResponse(
                    location.getId(),
                    location.getBuilding(),
                    location.getRoom(),
                    location.getNotes(),
                    location.isActive(),
                    location.label()
            );
        }
    }
}
