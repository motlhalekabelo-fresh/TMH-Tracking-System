package za.ac.richfield.tmh.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import za.ac.richfield.tmh.dao.UserDao;

@Component
public class DataInitializer implements CommandLineRunner {
    private final UserDao userDao;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserDao userDao, JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.userDao = userDao;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userDao.countUsers() > 0) {
            return;
        }

        // Seed Drivers matching Group 4 Report Section 8.3
        jdbcTemplate.update(
                "INSERT INTO drivers (driver_id, first_name, last_name, phone, email, account_status) VALUES " +
                "(101, 'Tebogo', 'Nedzamba', '0721014401', 't.nedzamba@tmh-fleet.co.za', 'ACTIVE'), " +
                "(102, 'Chantel', 'Khoza', '0731024402', 'c.khoza@tmh-fleet.co.za', 'ACTIVE'), " +
                "(104, 'Kabelo', 'Motlhale', '0781044404', 'k.motlhale@tmh-fleet.co.za', 'ACTIVE'), " +
                "(107, 'Siphiwe', 'Mxolwana', '0791074407', 's.mxolwana@tmh-fleet.co.za', 'DEACTIVATED')");
        jdbcTemplate.execute("SELECT setval(pg_get_serial_sequence('drivers', 'driver_id'), 110, true)");

        String adminHash = passwordEncoder.encode("Admin@1234");
        String driverHash = passwordEncoder.encode("Driver@1234");

        userDao.createUser(null, "admin", adminHash, "ADMINISTRATOR");
        userDao.createUser(104, "kabelo", driverHash, "DRIVER");
        userDao.createUser(101, "tebogo", driverHash, "DRIVER");
        userDao.createUser(102, "chantel", driverHash, "DRIVER");
        userDao.createUser(107, "siphiwe", driverHash, "DRIVER");

        // Seed Dispatches (including Test Dispatch #3 for Kganya Njikelane + ready-to-start dispatches for Kabelo)
        jdbcTemplate.update(
                "INSERT INTO dispatches (id, driver_id, policyholder_name, policyholder_phone, pickup_address, destination_address, scheduled_start, scheduled_end, status, notes) VALUES " +
                "(1, 104, 'Thabo Mokoena', '0824411001', 'Sandton City, Rivonia Rd, Sandton', 'Fourways Mall, William Nicol Dr, Fourways', CURRENT_TIMESTAMP - INTERVAL '2 days 4 hours', CURRENT_TIMESTAMP - INTERVAL '2 days 3 hours', 'COMPLETED', 'OUTsurance TMH #OUT-9921'), " +
                "(2, 104, 'Lerato Khumalo', '0834411002', 'Rosebank Mall, Bath Ave, Rosebank', 'The Village Estate, Bramley, Johannesburg', CURRENT_TIMESTAMP - INTERVAL '1 day 3 hours', CURRENT_TIMESTAMP - INTERVAL '1 day 2 hours', 'COMPLETED', 'OUTsurance TMH #OUT-9948'), " +
                "(3, 104, 'Kganya Njikelane', '0844411003', 'Maponya Mall, Chris Hani Rd, Soweto', 'Gold Reef City Precinct, Ormonde, Johannesburg', CURRENT_TIMESTAMP + INTERVAL '25 minutes', CURRENT_TIMESTAMP + INTERVAL '1 hour 25 minutes', 'SCHEDULED', 'Ready to Start Trip for Section 5.2.5 & ST-04'), " +
                "(4, 104, 'Naledi Molefe', '0714411004', 'Melrose Arch, Melrose North, Johannesburg', 'Midrand Gautrain Station, Midrand', CURRENT_TIMESTAMP + INTERVAL '2 hours', CURRENT_TIMESTAMP + INTERVAL '3 hours', 'SCHEDULED', 'Evening designated driver booking'), " +
                "(5, 101, 'Bongani Dlamini', '0764411005', 'Menlyn Park, Pretoria', 'Centurion Mall, Centurion', CURRENT_TIMESTAMP + INTERVAL '1 hour', CURRENT_TIMESTAMP + INTERVAL '2 hours', 'SCHEDULED', 'Pretoria South shift')");
        jdbcTemplate.execute("SELECT setval(pg_get_serial_sequence('dispatches', 'id'), 10, true)");

        // Seed Completed Trips for Kabelo so Weekly Invoicing & Fuel Reconciliation work immediately
        jdbcTemplate.update(
                "INSERT INTO trips (trip_id, dispatch_id, driver_id, start_time, end_time, distance_km, tracking_method, status) VALUES " +
                "(412, 1, 104, CURRENT_TIMESTAMP - INTERVAL '2 days 4 hours', CURRENT_TIMESTAMP - INTERVAL '2 days 3 hours 12 minutes', 16.40, 'GPS', 'COMPLETED'), " +
                "(418, 2, 104, CURRENT_TIMESTAMP - INTERVAL '1 day 3 hours', CURRENT_TIMESTAMP - INTERVAL '1 day 2 hours 20 minutes', 8.14, 'GPS', 'COMPLETED')");
        jdbcTemplate.execute("SELECT setval(pg_get_serial_sequence('trips', 'trip_id'), 450, true)");

        // Seed GPS breadcrumbs for Trip 412
        jdbcTemplate.update(
                "INSERT INTO gps_points (trip_id, latitude, longitude, accuracy_m, recorded_at) VALUES " +
                "(412, -26.1076, 28.0567, 6.5, CURRENT_TIMESTAMP - INTERVAL '2 days 4 hours'), " +
                "(412, -26.0650, 28.0310, 7.2, CURRENT_TIMESTAMP - INTERVAL '2 days 3 hours 35 minutes'), " +
                "(412, -26.0174, 28.0125, 5.8, CURRENT_TIMESTAMP - INTERVAL '2 days 3 hours 12 minutes')");

        // Seed Fuel Record
        jdbcTemplate.update(
                "INSERT INTO fuel_records (trip_id, driver_id, litres, cost_zar, station_name, recorded_at) VALUES " +
                "(412, 104, 12.50, 287.50, 'Engen Rivonia Convenience Centre', CURRENT_TIMESTAMP - INTERVAL '2 days 3 hours')");

        // Seed Reminder for Dispatch #3
        jdbcTemplate.update(
                "INSERT INTO reminders (dispatch_id, scheduled_for, status) VALUES (3, CURRENT_TIMESTAMP - INTERVAL '5 minutes', 'PENDING')");

        // Seed Initial Governance Audit Log Entry
        jdbcTemplate.update(
                "INSERT INTO audit_logs (acting_user_id, action, table_affected, record_id, details) VALUES " +
                "(1, 'DRIVER_DEACTIVATED', 'drivers', 107, 'Deactivated driver Siphiwe Mxolwana during fleet roster audit')");
    }
}
