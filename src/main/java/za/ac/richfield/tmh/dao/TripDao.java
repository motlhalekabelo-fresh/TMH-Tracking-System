package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.GpsPoint;
import za.ac.richfield.tmh.model.Trip;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class TripDao {
    private final JdbcTemplate jdbcTemplate;

    private static final String BASE_SELECT = """
            SELECT t.trip_id, t.dispatch_id, t.driver_id,
                   dr.first_name || ' ' || dr.last_name AS driver_name,
                   d.policyholder_name, d.pickup_address, d.destination_address,
                   t.invoice_id, t.start_time, t.end_time,
                   t.distance_km, t.tracking_method, t.correction_reason, t.status
            FROM trips t
            JOIN drivers dr ON dr.driver_id = t.driver_id
            JOIN dispatches d ON d.id = t.dispatch_id
            """;

    private static final RowMapper<Trip> TRIP_MAPPER = (rs, rowNum) -> {
        Trip t = new Trip();
        t.setTripId(rs.getInt("trip_id"));
        t.setDispatchId(rs.getInt("dispatch_id"));
        t.setDriverId(rs.getInt("driver_id"));
        t.setDriverName(rs.getString("driver_name"));
        t.setPolicyholderName(rs.getString("policyholder_name"));
        t.setPickupAddress(rs.getString("pickup_address"));
        t.setDestinationAddress(rs.getString("destination_address"));
        int invId = rs.getInt("invoice_id");
        t.setInvoiceId(rs.wasNull() ? null : invId);
        t.setStartTime(rs.getTimestamp("start_time").toLocalDateTime());
        Timestamp endTs = rs.getTimestamp("end_time");
        if (endTs != null) t.setEndTime(endTs.toLocalDateTime());
        t.setDistanceKm(rs.getBigDecimal("distance_km"));
        t.setTrackingMethod(rs.getString("tracking_method"));
        t.setCorrectionReason(rs.getString("correction_reason"));
        t.setStatus(rs.getString("status"));
        return t;
    };

    private static final RowMapper<GpsPoint> GPS_MAPPER = (rs, rowNum) -> {
        GpsPoint p = new GpsPoint();
        p.setPointId(rs.getInt("point_id"));
        p.setTripId(rs.getInt("trip_id"));
        p.setLatitude(rs.getDouble("latitude"));
        p.setLongitude(rs.getDouble("longitude"));
        p.setAccuracyM(rs.getDouble("accuracy_m"));
        p.setRecordedAt(rs.getTimestamp("recorded_at").toLocalDateTime());
        return p;
    };

    public TripDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Trip> findAll() {
        return jdbcTemplate.query(BASE_SELECT + " ORDER BY t.start_time DESC, t.trip_id DESC", TRIP_MAPPER);
    }

    public List<Trip> findByDriverId(int driverId) {
        return jdbcTemplate.query(BASE_SELECT + " WHERE t.driver_id = ? ORDER BY t.start_time DESC, t.trip_id DESC", TRIP_MAPPER, driverId);
    }

    public Optional<Trip> findById(int tripId) {
        var list = jdbcTemplate.query(BASE_SELECT + " WHERE t.trip_id = ?", TRIP_MAPPER, tripId);
        return list.stream().findFirst();
    }

    public Optional<Trip> findByDispatchId(int dispatchId) {
        var list = jdbcTemplate.query(BASE_SELECT + " WHERE t.dispatch_id = ?", TRIP_MAPPER, dispatchId);
        return list.stream().findFirst();
    }

    public int createTrip(int dispatchId, int driverId) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO trips (dispatch_id, driver_id, start_time, distance_km, tracking_method, status) VALUES (?, ?, CURRENT_TIMESTAMP, 0.00, 'GPS', 'IN_PROGRESS')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, dispatchId);
            ps.setInt(2, driverId);
            return ps;
        }, kh);
        var keys = kh.getKeys();
        if (keys != null && keys.get("trip_id") != null) {
            return ((Number) keys.get("trip_id")).intValue();
        }
        return kh.getKey().intValue();
    }

    public List<GpsPoint> findGpsPoints(int tripId) {
        return jdbcTemplate.query(
                "SELECT point_id, trip_id, latitude, longitude, accuracy_m, recorded_at FROM gps_points WHERE trip_id = ? ORDER BY recorded_at ASC, point_id ASC",
                GPS_MAPPER, tripId);
    }

    public Optional<GpsPoint> findLastGpsPoint(int tripId) {
        var list = jdbcTemplate.query(
                "SELECT point_id, trip_id, latitude, longitude, accuracy_m, recorded_at FROM gps_points WHERE trip_id = ? ORDER BY recorded_at DESC, point_id DESC LIMIT 1",
                GPS_MAPPER, tripId);
        return list.stream().findFirst();
    }

    public void insertGpsPoint(int tripId, double lat, double lon, double accuracyM) {
        jdbcTemplate.update(
                "INSERT INTO gps_points (trip_id, latitude, longitude, accuracy_m, recorded_at) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)",
                tripId, lat, lon, accuracyM);
    }

    public void updateDistance(int tripId, BigDecimal distanceKm) {
        jdbcTemplate.update("UPDATE trips SET distance_km = ? WHERE trip_id = ?", distanceKm, tripId);
    }

    public void completeTrip(int tripId) {
        jdbcTemplate.update(
                "UPDATE trips SET status = 'COMPLETED', end_time = CURRENT_TIMESTAMP WHERE trip_id = ?",
                tripId);
    }

    public void applyManualCorrection(int tripId, BigDecimal distanceKm, String reason) {
        jdbcTemplate.update(
                "UPDATE trips SET distance_km = ?, tracking_method = 'MANUAL', correction_reason = ? WHERE trip_id = ?",
                distanceKm, reason, tripId);
    }

    public List<Trip> findUninvoicedCompletedTripsForUpdate(int driverId, LocalDate start, LocalDate end) {
        String sql = BASE_SELECT + """
                WHERE t.driver_id = ?
                  AND t.status = 'COMPLETED'
                  AND t.invoice_id IS NULL
                  AND DATE(t.start_time) >= ?
                  AND DATE(t.start_time) <= ?
                ORDER BY t.start_time ASC
                FOR UPDATE OF t
                """;
        return jdbcTemplate.query(sql, TRIP_MAPPER, driverId, start, end);
    }

    public List<Trip> findByInvoiceId(int invoiceId) {
        return jdbcTemplate.query(BASE_SELECT + " WHERE t.invoice_id = ? ORDER BY t.start_time ASC", TRIP_MAPPER, invoiceId);
    }

    public void linkTripsToInvoice(List<Integer> tripIds, int invoiceId) {
        for (Integer id : tripIds) {
            jdbcTemplate.update("UPDATE trips SET invoice_id = ? WHERE trip_id = ?", invoiceId, id);
        }
    }

    public void unlinkTripsFromInvoice(int invoiceId) {
        jdbcTemplate.update("UPDATE trips SET invoice_id = NULL WHERE invoice_id = ?", invoiceId);
    }
}
