package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.FuelRecord;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@Repository
public class FuelDao {
    private final JdbcTemplate jdbcTemplate;

    private static final String BASE_SELECT = """
            SELECT f.fuel_id, f.trip_id, f.driver_id,
                   dr.first_name || ' ' || dr.last_name AS driver_name,
                   f.litres, f.cost_zar, f.station_name, f.recorded_at
            FROM fuel_records f
            JOIN drivers dr ON dr.driver_id = f.driver_id
            """;

    private static final RowMapper<FuelRecord> MAPPER = (rs, rowNum) -> {
        FuelRecord f = new FuelRecord();
        f.setFuelId(rs.getInt("fuel_id"));
        f.setTripId(rs.getInt("trip_id"));
        f.setDriverId(rs.getInt("driver_id"));
        f.setDriverName(rs.getString("driver_name"));
        f.setLitres(rs.getBigDecimal("litres"));
        f.setCostZar(rs.getBigDecimal("cost_zar"));
        f.setStationName(rs.getString("station_name"));
        f.setRecordedAt(rs.getTimestamp("recorded_at").toLocalDateTime());
        return f;
    };

    public FuelDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<FuelRecord> findAll() {
        return jdbcTemplate.query(BASE_SELECT + " ORDER BY f.recorded_at DESC, f.fuel_id DESC", MAPPER);
    }

    public List<FuelRecord> findByDriverId(int driverId) {
        return jdbcTemplate.query(BASE_SELECT + " WHERE f.driver_id = ? ORDER BY f.recorded_at DESC, f.fuel_id DESC", MAPPER, driverId);
    }

    public int create(int tripId, int driverId, BigDecimal litres, BigDecimal costZar, String stationName) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO fuel_records (trip_id, driver_id, litres, cost_zar, station_name, recorded_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, tripId);
            ps.setInt(2, driverId);
            ps.setBigDecimal(3, litres);
            ps.setBigDecimal(4, costZar);
            ps.setString(5, stationName);
            return ps;
        }, kh);
        var keys = kh.getKeys();
        if (keys != null && keys.get("fuel_id") != null) {
            return ((Number) keys.get("fuel_id")).intValue();
        }
        return kh.getKey().intValue();
    }
}
