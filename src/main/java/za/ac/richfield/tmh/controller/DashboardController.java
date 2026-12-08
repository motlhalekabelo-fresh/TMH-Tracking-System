package za.ac.richfield.tmh.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import za.ac.richfield.tmh.dao.AuditLogDao;
import za.ac.richfield.tmh.dao.ReminderDao;
import za.ac.richfield.tmh.model.AuditLog;
import za.ac.richfield.tmh.security.CustomUserDetails;
import za.ac.richfield.tmh.service.DashboardService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final DashboardService dashboardService;
    private final AuditLogDao auditLogDao;
    private final ReminderDao reminderDao;

    public DashboardController(DashboardService dashboardService, AuditLogDao auditLogDao, ReminderDao reminderDao) {
        this.dashboardService = dashboardService;
        this.auditLogDao = auditLogDao;
        this.reminderDao = reminderDao;
    }

    @GetMapping("/dashboard/summary")
    public Map<String, Object> summary(@AuthenticationPrincipal CustomUserDetails user) {
        return dashboardService.getSummary(user);
    }

    @GetMapping("/audit-logs")
    public List<AuditLog> auditLogs() {
        return auditLogDao.findAll();
    }

    @GetMapping("/reminders")
    public List<Map<String, Object>> reminders() {
        return reminderDao.findAllReminders();
    }

    @PostMapping("/reminders/trigger")
    public Map<String, Object> triggerReminders() {
        int sentCount = reminderDao.processDueReminders();
        return Map.of("sentCount", sentCount);
    }
}
