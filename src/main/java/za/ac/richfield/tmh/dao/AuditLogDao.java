package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.AuditLog;

import java.util.List;

@Repository
public class AuditLogDao {
    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<AuditLog> MAPPER = (rs, rowNum) -> {
        AuditLog log = new AuditLog();
        log.setLogId(rs.getInt("log_id"));
        log.setActingUserId(rs.getInt("acting_user_id"));
        log.setActingUsername(rs.getString("acting_username"));
        log.setAction(rs.getString("action"));
        log.setTableAffected(rs.getString("table_affected"));
        log.setRecordId(rs.getInt("record_id"));
        log.setDetails(rs.getString("details"));
        log.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        return log;
    };

    public AuditLogDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(int actingUserId, String action, String tableAffected, int recordId, String details) {
        jdbcTemplate.update(
                "INSERT INTO audit_logs (acting_user_id, action, table_affected, record_id, details, created_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                actingUserId, action, tableAffected, recordId, details);
    }

    public List<AuditLog> findAll() {
        return jdbcTemplate.query(
                """
                SELECT a.log_id, a.acting_user_id, u.username AS acting_username,
                       a.action, a.table_affected, a.record_id, a.details, a.created_at
                FROM audit_logs a
                JOIN users u ON u.user_id = a.acting_user_id
                ORDER BY a.created_at DESC, a.log_id DESC
                """, MAPPER);
    }
}
