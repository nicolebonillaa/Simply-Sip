package com.simplysip.service;

import com.simplysip.dto.CreateLocationRequest;
import com.simplysip.dto.LocationResponse;
import com.simplysip.model.Location;
import com.simplysip.repository.LocationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class LocationService {

    private final LocationRepository locationRepository;
    private final ReviewService reviewService;

    public LocationService(
            LocationRepository locationRepository,
            ReviewService reviewService) {

        this.locationRepository = locationRepository;
        this.reviewService = reviewService;
    }

    // Convert a cafe into a response with review statistics
    private LocationResponse toResponse(Location location) {

        LocationResponse response = new LocationResponse(location);

        response.setRatingSummary(
                reviewService.getCafeRatingSummary(location.getId()));

        return response;
    }

    public List<Location> findAll() {
        return locationRepository.findAll();
    }

    public List<LocationResponse> findAllResponses() {
        return locationRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public Optional<Location> findById(Long id) {
        return locationRepository.findById(id);
    }

    public Optional<LocationResponse> findResponseById(Long id) {
        return locationRepository.findById(id)
                .map(this::toResponse);
    }

    public Location create(CreateLocationRequest request) {
        Location location = new Location();
        apply(location, request);
        return locationRepository.save(location);
    }

    public LocationResponse createResponse(CreateLocationRequest request) {
        return toResponse(create(request));
    }

    public Optional<Location> update(Long id, Location updates) {
        return locationRepository.findById(id).map(existing -> {
            existing.setCafeName(updates.getCafeName());
            existing.setLocationName(updates.getLocationName());
            existing.setStreetAddress(updates.getStreetAddress());
            existing.setCity(updates.getCity());
            existing.setState(updates.getState());
            existing.setZip(updates.getZip());
            existing.setLatitude(updates.getLatitude());
            existing.setLongitude(updates.getLongitude());
            existing.setImageUrl(updates.getImageUrl());
            return locationRepository.save(existing);
        });
    }

    public boolean delete(Long id) {
        if (!locationRepository.existsById(id)) {
            return false;
        }

        locationRepository.deleteById(id);
        return true;
    }

    private static void apply(
            Location location,
            CreateLocationRequest request) {

        location.setCafeName(request.getCafeName());
        location.setLocationName(request.getLocationName());
        location.setStreetAddress(request.getStreetAddress());
        location.setCity(request.getCity());
        location.setState(request.getState());
        location.setZip(request.getZip());
        location.setLatitude(request.getLatitude());
        location.setLongitude(request.getLongitude());
        location.setImageUrl(request.getImageUrl());
    }
}