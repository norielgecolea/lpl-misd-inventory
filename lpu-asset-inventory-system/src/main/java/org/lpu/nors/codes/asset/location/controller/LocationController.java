package org.lpu.nors.codes.asset.location.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.lpu.nors.codes.asset.location.dto.LocationDtos.LocationRequest;
import org.lpu.nors.codes.asset.location.dto.LocationDtos.LocationResponse;
import org.lpu.nors.codes.asset.location.service.LocationService;
import org.lpu.nors.codes.asset.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/locations")
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping
    public List<LocationResponse> list() {
        return locationService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LocationResponse create(@Valid @RequestBody LocationRequest request) {
        return locationService.create(request, CurrentUser.require());
    }

    @PatchMapping("/{id}")
    public LocationResponse update(@PathVariable UUID id, @Valid @RequestBody LocationRequest request) {
        return locationService.update(id, request, CurrentUser.require());
    }
}
