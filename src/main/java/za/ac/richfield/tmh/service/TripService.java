package za.ac.richfield.tmh.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.ac.richfield.tmh.dao.AuditLogDao;
import za.ac.richfield.tmh.dao.DispatchDao;
import za.ac.richfield.tmh.dao.TripDao;
import za.ac.richfield.tmh.dto.GpsPointRequest;
import za.ac.richfield.tmh.dto.ManualCorrectionRequest;
import za.ac.richfield.tmh.exception.AccessDeniedException;
import za.ac.richfield.tmh.exception.ResourceNotFoundException;
import za.ac.richfield.tmh.model.DispatchRequest;
import za.ac.richfield.tmh.model.GpsPoint;
import za.ac.richfield.tmh.model.Trip;
import za.ac.richfield.tmh.security.CustomUserDetails;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@Service
public class TripService {
    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double MAX_ALLOWED_ACCURACY_M = 20.0;
    private static final double MIN_DISPLACEMENT_M = 10.0;

    private final TripDao tripDao;
    private final DispatchDao dispatchDao;
    private final AuditLogDao auditLogDao;

    public TripService(TripDao tripDao, DispatchDao dispatchDao, AuditLogDao auditLogDao) {
        this.tripDao = tripDao;
        this.dispatchDao = dispatchDao;
        this.auditLogDao = auditLogDao;
    }

    public List<Trip> listTrips(CustomUserDetails user) {
        if ("ADMINISTRATOR".equals(user.getRole())) {
            return tripDao.findAll();
        }
        return tripDao.findByDriverId(user.getDriverId());
    }

    public Trip getTrip(int tripId, CustomUserDetails user) {
        Trip trip = tripDao.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        enforceOwnershipOrAdmin(trip, user);
        return trip;
    }

    public List<GpsPoint> getTripPoints(int tripId, CustomUserDetails user) {
        Trip trip = getTrip(tripId, user);
        return tripDao.findGpsPoints(trip.getTripId());
    }

    @Transactional
    public Trip startTrip(int dispatchId, CustomUserDetails user) {
        DispatchRequest dispatch = dispatchDao.findById(dispatchId)
                .orElseThrow(() -> new ResourceNotFoundException("Dispatch not found: " + dispatchId));
        if (!"ADMINISTRATOR".equals(user.getRole()) && !dispatch.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("You can only start trips assigned to your own driver account.");
        }
        if ("IN_PROGRESS".equals(dispatch.getStatus())) {
            return tripDao.findByDispatchId(dispatchId)
                    .orElseThrow(() -> new ResourceNotFoundException("Active trip record missing for dispatch " + dispatchId));
        }
        if (!"SCHEDULED".equals(dispatch.getStatus())) {
            throw new IllegalArgumentException("Dispatch must be in SCHEDULED status to start a trip (current: " + dispatch.getStatus() + ").");
        }

        dispatchDao.updateStatus(dispatchId, "IN_PROGRESS");
        int tripId = tripDao.createTrip(dispatchId, dispatch.getDriverId());
        auditLogDao.insert(user.getUserId(), "TRIP_STARTED", "trips", tripId,
                "Started trip #" + tripId + " from dispatch #" + dispatchId);
        return tripDao.findById(tripId).orElseThrow();
    }

    @Transactional
    public Map<String, Object> recordGpsPoint(int tripId, GpsPointRequest req, CustomUserDetails user) {
        Trip trip = getTrip(tripId, user);
        if (!"IN_PROGRESS".equals(trip.getStatus())) {
            throw new IllegalArgumentException("GPS coordinates can only be recorded for IN_PROGRESS trips.");
        }
        if (req.accuracyM() > MAX_ALLOWED_ACCURACY_M) {
            throw new IllegalArgumentException(
                    "GPS reading rejected: accuracy " + req.accuracyM() + "m exceeds maximum allowed 20.0m threshold.");
        }

        var lastPointOpt = tripDao.findLastGpsPoint(tripId);
        double segmentKm = 0.0;

        if (lastPointOpt.isPresent()) {
            GpsPoint prev = lastPointOpt.get();
            segmentKm = calculateHaversineKm(prev.getLatitude(), prev.getLongitude(), req.latitude(), req.longitude());
            double segmentMeters = segmentKm * 1000.0;
            if (segmentMeters < MIN_DISPLACEMENT_M) {
                return Map.of(
                        "accepted", false,
                        "reason", "Stationary drift filtered (< 10m displacement: " + String.format("%.2f", segmentMeters) + "m)",
                        "distanceKm", trip.getDistanceKm()
                );
            }
        }

        tripDao.insertGpsPoint(tripId, req.latitude(), req.longitude(), req.accuracyM());
        BigDecimal updatedDistance = trip.getDistanceKm()
                .add(BigDecimal.valueOf(segmentKm))
                .setScale(2, RoundingMode.HALF_UP);
        tripDao.updateDistance(tripId, updatedDistance);

        return Map.of(
                "accepted", true,
                "segmentKm", BigDecimal.valueOf(segmentKm).setScale(3, RoundingMode.HALF_UP),
                "distanceKm", updatedDistance
        );
    }

    @Transactional
    public Trip completeTrip(int tripId, CustomUserDetails user) {
        Trip trip = getTrip(tripId, user);
        if (!"IN_PROGRESS".equals(trip.getStatus())) {
            throw new IllegalArgumentException("Only IN_PROGRESS trips can be completed.");
        }
        tripDao.completeTrip(tripId);
        dispatchDao.updateStatus(trip.getDispatchId(), "COMPLETED");
        auditLogDao.insert(user.getUserId(), "TRIP_COMPLETED", "trips", tripId,
                "Completed trip #" + tripId + " with distance " + trip.getDistanceKm() + " km");
        return tripDao.findById(tripId).orElseThrow();
    }

    @Transactional
    public Trip flagManualCorrection(int tripId, ManualCorrectionRequest req, CustomUserDetails user) {
        Trip trip = getTrip(tripId, user);
        if (req.correctionReason() == null || req.correctionReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Correction reason is mandatory for manual distance overrides.");
        }
        if (trip.getInvoiceId() != null) {
            throw new IllegalArgumentException("Cannot override distance on a trip that is already linked to an invoice.");
        }
        BigDecimal corrected = req.correctedDistanceKm().setScale(2, RoundingMode.HALF_UP);
        tripDao.applyManualCorrection(tripId, corrected, req.correctionReason().trim());
        auditLogDao.insert(user.getUserId(), "MANUAL_DISTANCE_CORRECTION", "trips", tripId,
                "Adjusted trip #" + tripId + " distance to " + corrected + " km: " + req.correctionReason().trim());
        return tripDao.findById(tripId).orElseThrow();
    }

    public double calculateHaversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    private void enforceOwnershipOrAdmin(Trip trip, CustomUserDetails user) {
        if (!"ADMINISTRATOR".equals(user.getRole()) && !trip.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("Access denied to trip #" + trip.getTripId());
        }
    }
}
