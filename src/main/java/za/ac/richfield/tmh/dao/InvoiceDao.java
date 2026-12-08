package za.ac.richfield.tmh.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import za.ac.richfield.tmh.model.Invoice;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class InvoiceDao {
    private final JdbcTemplate jdbcTemplate;

    private static final String BASE_SELECT = """
            SELECT i.invoice_id, i.invoice_number, i.driver_id,
                   dr.first_name || ' ' || dr.last_name AS driver_name,
                   dr.email AS driver_email,
                   i.period_start, i.period_end, i.total_trips,
                   i.total_distance_km, i.rate_per_km, i.total_amount_zar,
                   i.status, i.cancellation_reason, i.issued_at
            FROM invoices i
            JOIN drivers dr ON dr.driver_id = i.driver_id
            """;

    private static final RowMapper<Invoice> MAPPER = (rs, rowNum) -> {
        Invoice inv = new Invoice();
        inv.setInvoiceId(rs.getInt("invoice_id"));
        inv.setInvoiceNumber(rs.getString("invoice_number"));
        inv.setDriverId(rs.getInt("driver_id"));
        inv.setDriverName(rs.getString("driver_name"));
        inv.setDriverEmail(rs.getString("driver_email"));
        inv.setPeriodStart(rs.getDate("period_start").toLocalDate());
        inv.setPeriodEnd(rs.getDate("period_end").toLocalDate());
        inv.setTotalTrips(rs.getInt("total_trips"));
        inv.setTotalDistanceKm(rs.getBigDecimal("total_distance_km"));
        inv.setRatePerKm(rs.getBigDecimal("rate_per_km"));
        inv.setTotalAmountZar(rs.getBigDecimal("total_amount_zar"));
        inv.setStatus(rs.getString("status"));
        inv.setCancellationReason(rs.getString("cancellation_reason"));
        inv.setIssuedAt(rs.getTimestamp("issued_at").toLocalDateTime());
        return inv;
    };

    public InvoiceDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Invoice> findAll() {
        return jdbcTemplate.query(BASE_SELECT + " ORDER BY i.issued_at DESC, i.invoice_id DESC", MAPPER);
    }

    public List<Invoice> findByDriverId(int driverId) {
        return jdbcTemplate.query(BASE_SELECT + " WHERE i.driver_id = ? ORDER BY i.issued_at DESC, i.invoice_id DESC", MAPPER, driverId);
    }

    public Optional<Invoice> findById(int invoiceId) {
        var list = jdbcTemplate.query(BASE_SELECT + " WHERE i.invoice_id = ?", MAPPER, invoiceId);
        return list.stream().findFirst();
    }

    public int create(String invoiceNumber, int driverId, LocalDate periodStart, LocalDate periodEnd,
                      int totalTrips, BigDecimal totalDistanceKm, BigDecimal ratePerKm, BigDecimal totalAmountZar) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO invoices
                    (invoice_number, driver_id, period_start, period_end, total_trips, total_distance_km, rate_per_km, total_amount_zar, status, issued_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ISSUED', CURRENT_TIMESTAMP)
                    """, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, invoiceNumber);
            ps.setInt(2, driverId);
            ps.setDate(3, Date.valueOf(periodStart));
            ps.setDate(4, Date.valueOf(periodEnd));
            ps.setInt(5, totalTrips);
            ps.setBigDecimal(6, totalDistanceKm);
            ps.setBigDecimal(7, ratePerKm);
            ps.setBigDecimal(8, totalAmountZar);
            return ps;
        }, kh);
        var keys = kh.getKeys();
        if (keys != null && keys.get("invoice_id") != null) {
            return ((Number) keys.get("invoice_id")).intValue();
        }
        return kh.getKey().intValue();
    }

    public void markPaid(int invoiceId) {
        jdbcTemplate.update("UPDATE invoices SET status = 'PAID' WHERE invoice_id = ?", invoiceId);
    }

    public void cancel(int invoiceId, String reason) {
        jdbcTemplate.update("UPDATE invoices SET status = 'CANCELLED', cancellation_reason = ? WHERE invoice_id = ?", reason, invoiceId);
    }
}
