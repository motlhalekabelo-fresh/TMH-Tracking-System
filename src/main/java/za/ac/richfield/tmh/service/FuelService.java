package za.ac.richfield.tmh.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.ac.richfield.tmh.dao.FuelDao;
import za.ac.richfield.tmh.dao.TripDao;
import za.ac.richfield.tmh.dto.FuelCreateRequest;
import za.ac.richfield.tmh.exception.AccessDeniedException;
import za.ac.richfield.tmh.exception.ResourceNotFoundException;
import za.ac.richfield.tmh.model.FuelRecord;
import za.ac.richfield.tmh.model.Trip;
import za.ac.richfield.tmh.security.CustomUserDetails;

import java.math.BigDecimal;
import java.util.List;

@Service
public class FuelService {
    private final FuelDao fuelDao;
    private final TripDao tripDao;

    public FuelService(FuelDao fuelDao, TripDao tripDao) {
        this.fuelDao = fuelDao;
        this.tripDao = tripDao;
    }

    public List<FuelRecord> listFuelRecords(CustomUserDetails user) {
        if ("ADMINISTRATOR".equals(user.getRole())) {
            return fuelDao.findAll();
        }
        return fuelDao.findByDriverId(user.getDriverId());
    }

    @Transactional
    public FuelRecord recordFuel(FuelCreateRequest req, CustomUserDetails user) {
        if (req.litres() == null || req.litres().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Fuel litres must be greater than zero.");
        }
        if (req.costZar() == null || req.costZar().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Fuel cost cannot be negative.");
        }
        Trip trip = tripDao.findById(req.tripId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent trip not found: " + req.tripId()));
        if (!"ADMINISTRATOR".equals(user.getRole()) && !trip.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("You can only log fuel against your own trips.");
        }

        int fuelId = fuelDao.create(trip.getTripId(), trip.getDriverId(), req.litres(), req.costZar(), req.stationName().trim());
        return fuelDao.findAll().stream()
                .filter(f -> f.getFuelId().equals(fuelId))
                .findFirst()
                .orElseThrow();
    }
}
