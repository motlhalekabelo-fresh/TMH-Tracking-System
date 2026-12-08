package za.ac.richfield.tmh.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import za.ac.richfield.tmh.dao.AuditLogDao;
import za.ac.richfield.tmh.dao.DispatchDao;
import za.ac.richfield.tmh.dao.DriverDao;
import za.ac.richfield.tmh.dao.ReminderDao;
import za.ac.richfield.tmh.dto.DispatchCreateRequest;
import za.ac.richfield.tmh.exception.AccessDeniedException;
import za.ac.richfield.tmh.exception.ResourceNotFoundException;
import za.ac.richfield.tmh.exception.ScheduleConflictException;
import za.ac.richfield.tmh.model.DispatchRequest;
import za.ac.richfield.tmh.model.Driver;
import za.ac.richfield.tmh.security.CustomUserDetails;

import java.util.List;

@Service
public class DispatchService {
    private final DispatchDao dispatchDao;
    private final DriverDao driverDao;
    private final ReminderDao reminderDao;
    private final AuditLogDao auditLogDao;

    public DispatchService(DispatchDao dispatchDao, DriverDao driverDao, ReminderDao reminderDao, AuditLogDao auditLogDao) {
        this.dispatchDao = dispatchDao;
        this.driverDao = driverDao;
        this.reminderDao = reminderDao;
        this.auditLogDao = auditLogDao;
    }

    public List<DispatchRequest> listDispatches(CustomUserDetails user) {
        if ("ADMINISTRATOR".equals(user.getRole())) {
            return dispatchDao.findAll();
        }
        return dispatchDao.findByDriverId(user.getDriverId());
    }

    @Transactional
    public DispatchRequest createDispatch(DispatchCreateRequest req, CustomUserDetails user) {
        if (!"ADMINISTRATOR".equals(user.getRole()) && !req.driverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("Drivers can only create dispatches assigned to their own profile.");
        }
        if (!req.scheduledEnd().isAfter(req.scheduledStart())) {
            throw new IllegalArgumentException("Estimated end time must be strictly after scheduled start time.");
        }
        Driver driver = driverDao.findById(req.driverId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + req.driverId()));
        if (!"ACTIVE".equalsIgnoreCase(driver.getAccountStatus())) {
            throw new IllegalArgumentException("Cannot assign a dispatch to a deactivated driver.");
        }

        boolean hasOverlap = dispatchDao.checkOverlap(req.driverId(), req.scheduledStart(), req.scheduledEnd(), null);
        if (hasOverlap) {
            throw new ScheduleConflictException(
                    "Schedule conflict detected: an active dispatch overlaps the requested time window.");
        }

        int id = dispatchDao.create(
                req.driverId(), req.policyholderName(), req.policyholderPhone(),
                req.pickupAddress(), req.destinationAddress(),
                req.scheduledStart(), req.scheduledEnd(), req.notes());
        reminderDao.ensureReminderForDispatch(id, req.scheduledStart());
        auditLogDao.insert(user.getUserId(), "DISPATCH_CREATED", "dispatches", id,
                "Scheduled dispatch #" + id + " for policyholder " + req.policyholderName());
        return dispatchDao.findById(id).orElseThrow();
    }

    @Transactional
    public DispatchRequest updateDispatch(int id, DispatchCreateRequest req, CustomUserDetails user) {
        DispatchRequest existing = dispatchDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dispatch not found: " + id));
        if (!"ADMINISTRATOR".equals(user.getRole()) && !existing.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("You do not have permission to edit this dispatch.");
        }
        if (!"SCHEDULED".equals(existing.getStatus())) {
            throw new IllegalArgumentException("Only SCHEDULED dispatches can be edited.");
        }
        if (!req.scheduledEnd().isAfter(req.scheduledStart())) {
            throw new IllegalArgumentException("Estimated end time must be strictly after scheduled start time.");
        }

        boolean hasOverlap = dispatchDao.checkOverlap(req.driverId(), req.scheduledStart(), req.scheduledEnd(), id);
        if (hasOverlap) {
            throw new ScheduleConflictException(
                    "Schedule conflict detected: an active dispatch overlaps the requested time window.");
        }

        dispatchDao.update(id, req.driverId(), req.policyholderName(), req.policyholderPhone(),
                req.pickupAddress(), req.destinationAddress(), req.scheduledStart(), req.scheduledEnd(), req.notes());
        reminderDao.ensureReminderForDispatch(id, req.scheduledStart());
        return dispatchDao.findById(id).orElseThrow();
    }

    @Transactional
    public DispatchRequest cancelDispatch(int id, CustomUserDetails user) {
        DispatchRequest existing = dispatchDao.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dispatch not found: " + id));
        if (!"ADMINISTRATOR".equals(user.getRole()) && !existing.getDriverId().equals(user.getDriverId())) {
            throw new AccessDeniedException("You do not have permission to cancel this dispatch.");
        }
        if (!"SCHEDULED".equals(existing.getStatus())) {
            throw new IllegalArgumentException("Only SCHEDULED dispatches can be cancelled.");
        }
        dispatchDao.updateStatus(id, "CANCELLED");
        auditLogDao.insert(user.getUserId(), "DISPATCH_CANCELLED", "dispatches", id,
                "Cancelled dispatch #" + id + " (" + existing.getPolicyholderName() + ")");
        return dispatchDao.findById(id).orElseThrow();
    }
}
