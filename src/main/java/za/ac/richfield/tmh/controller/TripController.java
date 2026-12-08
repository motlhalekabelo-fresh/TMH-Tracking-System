package za.ac.richfield.tmh.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import za.ac.richfield.tmh.dto.GpsPointRequest;
import za.ac.richfield.tmh.dto.ManualCorrectionRequest;
import za.ac.richfield.tmh.model.GpsPoint;
import za.ac.richfield.tmh.model.Trip;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.service.TripService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trips")
public class TripController {
    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @GetMapping
    public List<Trip> list(@AuthenticationPrincipal CustomUserDetails user) {
        return tripService.listTrips(user);
    }

    @GetMapping("/{tripId}")
    public Trip getOne(@PathVariable int tripId, @AuthenticationPrincipal CustomUserDetails user) {
        return tripService.getTrip(tripId, user);
    }

    @GetMapping("/{tripId}/gps")
    public List<GpsPoint> getGpsPoints(@PathVariable int tripId, @AuthenticationPrincipal CustomUserDetails user) {
        return tripService.getTripPoints(tripId, user);
    }

    @PostMapping("/start/{dispatchId}")
    public Trip startTrip(@PathVariable int dispatchId, @AuthenticationPrincipal CustomUserDetails user) {
        return tripService.startTrip(dispatchId, user);
    }

    @PostMapping("/{tripId}/gps")
    public Map<String, Object> recordGps(@PathVariable int tripId, @Valid @RequestBody GpsPointRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return tripService.recordGpsPoint(tripId, req, user);
    }

    @PostMapping("/{tripId}/complete")
    public Trip completeTrip(@PathVariable int tripId, @AuthenticationPrincipal CustomUserDetails user) {
        return tripService.completeTrip(tripId, user);
    }

    @PostMapping("/{tripId}/manual-correction")
    public Trip manualCorrection(@PathVariable int tripId, @Valid @RequestBody ManualCorrectionRequest req, @AuthenticationPrincipal CustomUserDetails user) {
        return tripService.flagManualCorrection(tripId, req, user);
    }
}
