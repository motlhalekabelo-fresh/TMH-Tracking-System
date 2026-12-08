package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.Driver;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class DriverDao {
    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<Driver> MAPPER = (rs, rowNum) -> {
        Driver d = new Driver();
        d.setDriverId(rs.getInt("driver_id"));
        d.setFirstName(rs.getString("first_name"));
        d.setLastName(rs.getString("last_name"));
        d.setPhone(rs.getString("phone"));
        d.setEmail(rs.getString("email"));
        d.setAccountStatus(rs.getString("account_status"));
        var ts = rs.getTimestamp("created_at");
        if (ts != null) d.setCreatedAt(ts.toLocalDateTime());
        return d;
    };

    public DriverDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Driver> findAll() {
        return jdbcTemplate.query(
                "SELECT driver_id, first_name, last_name, phone, email, account_status, created_at FROM drivers ORDER BY driver_id",
                MAPPER);
    }

    public Optional<Driver> findById(int driverId) {
        var list = jdbcTemplate.query(
                "SELECT driver_id, first_name, last_name, phone, email, account_status, created_at FROM drivers WHERE driver_id = ?",
                MAPPER, driverId);
        return list.stream().findFirst();
    }

    public int create(String firstName, String lastName, String phone, String email) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO drivers (first_name, last_name, phone, email, account_status) VALUES (?, ?, ?, ?, 'ACTIVE')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, firstName);
            ps.setString(2, lastName);
            ps.setString(3, phone);
            ps.setString(4, email);
            return ps;
        }, kh);
        var keys = kh.getKeys();
        if (keys != null && keys.get("driver_id") != null) {
            return ((Number) keys.get("driver_id")).intValue();
        }
        return kh.getKey().intValue();
    }

    public void updateStatus(int driverId, String status) {
        jdbcTemplate.update("UPDATE drivers SET account_status = ? WHERE driver_id = ?", status, driverId);
    }
}
