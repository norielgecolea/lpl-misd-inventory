package org.lpu.nors.codes.asset.location.service;

import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.service.AuditService;
import org.lpu.nors.codes.asset.common.Texts;
import org.lpu.nors.codes.asset.location.dto.LocationDtos.LocationRequest;
import org.lpu.nors.codes.asset.location.dto.LocationDtos.LocationResponse;
import org.lpu.nors.codes.asset.location.model.Location;
import org.lpu.nors.codes.asset.location.repository.LocationRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LocationService {

    private final LocationRepository locationRepository;
    private final AuditService auditService;

    public LocationService(LocationRepository locationRepository, AuditService auditService) {
        this.locationRepository = locationRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<LocationResponse> list() {
        return locationRepository.findAllByOrderByBuildingAscRoomAsc().stream().map(LocationResponse::from).toList();
    }

    @Transactional
    public LocationResponse create(LocationRequest request, AuthenticatedUser actor) {
        String building = Texts.required(request.building(), "Building");
        String room = Texts.required(request.room(), "Room");
        locationRepository.findByBuildingIgnoreCaseAndRoomIgnoreCase(building, room).ifPresent(found -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That location already exists");
        });
        Location location = new Location();
        apply(location, request, building, room);
        locationRepository.save(location);
        auditService.record(actor, "CREATE_LOCATION", "LOCATION", location.getId(), location.label());
        return LocationResponse.from(location);
    }

    @Transactional
    public LocationResponse update(UUID id, LocationRequest request, AuthenticatedUser actor) {
        Location location = require(id);
        String building = Texts.required(request.building(), "Building");
        String room = Texts.required(request.room(), "Room");
        locationRepository.findByBuildingIgnoreCaseAndRoomIgnoreCase(building, room).ifPresent(found -> {
            if (!found.getId().equals(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That location already exists");
            }
        });
        apply(location, request, building, room);
        locationRepository.save(location);
        auditService.record(actor, "UPDATE_LOCATION", "LOCATION", location.getId(), location.label());
        return LocationResponse.from(location);
    }

    public Location require(UUID id) {
        return locationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Location was not found"));
    }

    public Location requireActive(UUID id) {
        if (id == null) {
            return null;
        }
        Location location = require(id);
        if (!location.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That location is inactive");
        }
        return location;
    }

    private static void apply(Location location, LocationRequest request, String building, String room) {
        location.setBuilding(building);
        location.setRoom(room);
        location.setNotes(Texts.trimToNull(request.notes()));
        location.setActive(request.active());
    }
}
