package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.DispatchRequest;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class DispatchDao {
    private final JdbcTemplate jdbcTemplate;

    private static final String BASE_SELECT = """
            SELECT d.id, d.driver_id,
                   dr.first_name || ' ' || dr.last_name AS driver_name,
                   d.policyholder_name, d.policyholder_phone,
                   d.pickup_address, d.destination_address,
                   d.scheduled_start, d.scheduled_end, d.status, d.notes,
                   t.trip_id AS active_trip_id
            FROM dispatches d
            JOIN drivers dr ON dr.driver_id = d.driver_id
            LEFT JOIN trips t ON t.dispatch_id = d.id
            """;

    private static final RowMapper<DispatchRequest> MAPPER = (rs, rowNum) -> {
        DispatchRequest d = new DispatchRequest();
        d.setId(rs.getInt("id"));
        d.setDriverId(rs.getInt("driver_id"));
        d.setDriverName(rs.getString("driver_name"));
        d.setPolicyholderName(rs.getString("policyholder_name"));
        d.setPolicyholderPhone(rs.getString("policyholder_phone"));
        d.setPickupAddress(rs.getString("pickup_address"));
        d.setDestinationAddress(rs.getString("destination_address"));
        d.setScheduledStart(rs.getTimestamp("scheduled_start").toLocalDateTime());
        d.setScheduledEnd(rs.getTimestamp("scheduled_end").toLocalDateTime());
        d.setStatus(rs.getString("status"));
        d.setNotes(rs.getString("notes"));
        int tId = rs.getInt("active_trip_id");
        d.setActiveTripId(rs.wasNull() ? null : tId);
        return d;
    };

    public DispatchDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<DispatchRequest> findAll() {
        return jdbcTemplate.query(BASE_SELECT + " ORDER BY d.scheduled_start DESC, d.id DESC", MAPPER);
    }

    public List<DispatchRequest> findByDriverId(int driverId) {
        return jdbcTemplate.query(BASE_SELECT + " WHERE d.driver_id = ? ORDER BY d.scheduled_start DESC, d.id DESC", MAPPER, driverId);
    }

    public Optional<DispatchRequest> findById(int id) {
        var list = jdbcTemplate.query(BASE_SELECT + " WHERE d.id = ?", MAPPER, id);
        return list.stream().findFirst();
    }

    public boolean checkOverlap(int driverId, LocalDateTime start, LocalDateTime end, Integer excludeDispatchId) {
        String sql = """
                SELECT COUNT(*) FROM dispatches
                WHERE driver_id = ?
                  AND status IN ('SCHEDULED', 'IN_PROGRESS')
                  AND scheduled_start < ?
                  AND scheduled_end > ?
                """;
        Integer count;
        if (excludeDispatchId != null) {
            sql += " AND id <> ?";
            count = jdbcTemplate.queryForObject(sql, Integer.class,
                    driverId, Timestamp.valueOf(end), Timestamp.valueOf(start), excludeDispatchId);
        } else {
            count = jdbcTemplate.queryForObject(sql, Integer.class,
                    driverId, Timestamp.valueOf(end), Timestamp.valueOf(start));
        }
        return count != null && count > 0;
    }

    public int create(int driverId, String policyholderName, String policyholderPhone,
                      String pickupAddress, String destinationAddress,
                      LocalDateTime scheduledStart, LocalDateTime scheduledEnd, String notes) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO dispatches
                    (driver_id, policyholder_name, policyholder_phone, pickup_address, destination_address, scheduled_start, scheduled_end, status, notes)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'SCHEDULED', ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, driverId);
            ps.setString(2, policyholderName);
            ps.setString(3, policyholderPhone);
            ps.setString(4, pickupAddress);
            ps.setString(5, destinationAddress);
            ps.setTimestamp(6, Timestamp.valueOf(scheduledStart));
            ps.setTimestamp(7, Timestamp.valueOf(scheduledEnd));
            ps.setString(8, notes);
            return ps;
        }, kh);
        var keys = kh.getKeys();
        if (keys != null && keys.get("id") != null) {
            return ((Number) keys.get("id")).intValue();
        }
        return kh.getKey().intValue();
    }

    public void update(int id, int driverId, String policyholderName, String policyholderPhone,
                       String pickupAddress, String destinationAddress,
                       LocalDateTime scheduledStart, LocalDateTime scheduledEnd, String notes) {
        jdbcTemplate.update(
                """
                UPDATE dispatches
                SET driver_id = ?, policyholder_name = ?, policyholder_phone = ?,
                    pickup_address = ?, destination_address = ?,
                    scheduled_start = ?, scheduled_end = ?, notes = ?
                WHERE id = ?
                """,
                driverId, policyholderName, policyholderPhone,
                pickupAddress, destinationAddress,
                Timestamp.valueOf(scheduledStart), Timestamp.valueOf(scheduledEnd), notes, id);
    }

    public void updateStatus(int id, String status) {
        jdbcTemplate.update("UPDATE dispatches SET status = ? WHERE id = ?", status, id);
    }
}
