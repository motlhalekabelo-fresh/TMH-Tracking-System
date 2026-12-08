package za.ac.richfield.tmh.service;

import org.springframework.stereotype.Service;
import za.ac.richfield.tmh.dao.DispatchDao;
import za.ac.richfield.tmh.dao.FuelDao;
import za.ac.richfield.tmh.dao.InvoiceDao;
import za.ac.richfield.tmh.dao.TripDao;
import za.ac.richfield.tmh.model.DispatchRequest;
import za.ac.richfield.tmh.model.FuelRecord;
import za.ac.richfield.tmh.model.Invoice;
import za.ac.richfield.tmh.model.Trip;
import za.ac.richfield.tmh.security.CustomUserDetails;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {
    private final DispatchDao dispatchDao;
    private final TripDao tripDao;
    private final FuelDao fuelDao;
    private final InvoiceDao invoiceDao;

    public DashboardService(DispatchDao dispatchDao, TripDao tripDao, FuelDao fuelDao, InvoiceDao invoiceDao) {
        this.dispatchDao = dispatchDao;
        this.tripDao = tripDao;
        this.fuelDao = fuelDao;
        this.invoiceDao = invoiceDao;
    }

    public Map<String, Object> getSummary(CustomUserDetails user) {
        boolean isAdmin = "ADMINISTRATOR".equals(user.getRole());
        List<DispatchRequest> dispatches = isAdmin ? dispatchDao.findAll() : dispatchDao.findByDriverId(user.getDriverId());
        List<Trip> trips = isAdmin ? tripDao.findAll() : tripDao.findByDriverId(user.getDriverId());
        List<FuelRecord> fuel = isAdmin ? fuelDao.findAll() : fuelDao.findByDriverId(user.getDriverId());
        List<Invoice> invoices = isAdmin ? invoiceDao.findAll() : invoiceDao.findByDriverId(user.getDriverId());

        long scheduledDispatches = dispatches.stream().filter(d -> "SCHEDULED".equals(d.getStatus())).count();
        long activeTrips = trips.stream().filter(t -> "IN_PROGRESS".equals(t.getStatus())).count();
        List<Trip> completedTrips = trips.stream().filter(t -> "COMPLETED".equals(t.getStatus())).toList();

        BigDecimal totalDistanceKm = completedTrips.stream()
                .map(Trip::getDistanceKm)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalFuelLitres = fuel.stream()
                .map(FuelRecord::getLitres)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalFuelCostZar = fuel.stream()
                .map(FuelRecord::getCostZar)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal grossInvoicedZar = invoices.stream()
                .filter(i -> !"CANCELLED".equals(i.getStatus()))
                .map(Invoice::getTotalAmountZar)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal netAfterFuelZar = grossInvoicedZar.subtract(totalFuelCostZar).setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scheduledDispatches", scheduledDispatches);
        result.put("activeTrips", activeTrips);
        result.put("completedTrips", completedTrips.size());
        result.put("totalDistanceKm", totalDistanceKm);
        result.put("totalFuelLitres", totalFuelLitres);
        result.put("totalFuelCostZar", totalFuelCostZar);
        result.put("grossInvoicedZar", grossInvoicedZar);
        result.put("netAfterFuelZar", netAfterFuelZar);
        return result;
    }
}
