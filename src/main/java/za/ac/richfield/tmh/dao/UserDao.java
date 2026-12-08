package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.User;

import java.util.Optional;

@Repository
public class UserDao {
    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<User> MAPPER = (rs, rowNum) -> {
        User u = new User();
        u.setUserId(rs.getInt("user_id"));
        int dId = rs.getInt("driver_id");
        u.setDriverId(rs.wasNull() ? null : dId);
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(rs.getString("role"));
        return u;
    };

    public UserDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<User> findByUsername(String username) {
        var list = jdbcTemplate.query(
                "SELECT user_id, driver_id, username, password_hash, role FROM users WHERE LOWER(username) = LOWER(?)",
                MAPPER, username);
        return list.stream().findFirst();
    }

    public int countUsers() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        return count == null ? 0 : count;
    }

    public void createUser(Integer driverId, String username, String passwordHash, String role) {
        jdbcTemplate.update(
                "INSERT INTO users (driver_id, username, password_hash, role) VALUES (?, ?, ?, ?)",
                driverId, username, passwordHash, role);
    }
}
