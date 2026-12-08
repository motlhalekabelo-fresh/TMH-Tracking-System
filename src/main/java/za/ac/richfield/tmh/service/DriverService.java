package za.ac.richfield.tmh.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.ac.richfield.tmh.dao.AuditLogDao;
import za.ac.richfield.tmh.dao.DriverDao;
import za.ac.richfield.tmh.dao.UserDao;
import za.ac.richfield.tmh.dto.DriverCreateRequest;
import za.ac.richfield.tmh.exception.AccessDeniedException;
import za.ac.richfield.tmh.exception.ResourceNotFoundException;
import za.ac.richfield.tmh.model.Driver;
import za.ac.richfield.tmh.security.CustomUserDetails;

import java.util.List;

@Service
public class DriverService {
    private final DriverDao driverDao;
    private final UserDao userDao;
    private final AuditLogDao auditLogDao;
    private final PasswordEncoder passwordEncoder;

    public DriverService(DriverDao driverDao, UserDao userDao, AuditLogDao auditLogDao, PasswordEncoder passwordEncoder) {
        this.driverDao = driverDao;
        this.userDao = userDao;
        this.auditLogDao = auditLogDao;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Driver> listDrivers(CustomUserDetails user) {
        if ("ADMINISTRATOR".equals(user.getRole())) {
            return driverDao.findAll();
        }
        return driverDao.findById(user.getDriverId()).map(List::of).orElse(List.of());
    }

    @Transactional
    public Driver createDriver(DriverCreateRequest req, CustomUserDetails actor) {
        if (!"ADMINISTRATOR".equals(actor.getRole())) {
            throw new AccessDeniedException("Only administrators can register new drivers.");
        }
        int driverId = driverDao.create(req.firstName(), req.lastName(), req.phone(), req.email());
        userDao.createUser(driverId, req.username(), passwordEncoder.encode(req.password()), "DRIVER");
        auditLogDao.insert(actor.getUserId(), "DRIVER_CREATED", "drivers", driverId,
                "Registered driver " + req.firstName() + " " + req.lastName());
        return driverDao.findById(driverId).orElseThrow();
    }

    @Transactional
    public Driver deactivateDriver(int driverId, CustomUserDetails actor) {
        if (!"ADMINISTRATOR".equals(actor.getRole())) {
            throw new AccessDeniedException("Only administrators can deactivate driver profiles.");
        }
        Driver driver = driverDao.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));
        driverDao.updateStatus(driverId, "DEACTIVATED");
        auditLogDao.insert(actor.getUserId(), "DRIVER_DEACTIVATED", "drivers", driverId,
                "Deactivated driver " + driver.getFullName() + " (historical records preserved)");
        return driverDao.findById(driverId).orElseThrow();
    }

    @Transactional
    public Driver activateDriver(int driverId, CustomUserDetails actor) {
        if (!"ADMINISTRATOR".equals(actor.getRole())) {
            throw new AccessDeniedException("Only administrators can reactivate driver profiles.");
        }
        Driver driver = driverDao.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));
        driverDao.updateStatus(driverId, "ACTIVE");
        auditLogDao.insert(actor.getUserId(), "DRIVER_ACTIVATED", "drivers", driverId,
                "Reactivated driver " + driver.getFullName());
        return driverDao.findById(driverId).orElseThrow();
    }
}
