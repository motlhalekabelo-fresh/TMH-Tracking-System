package za.ac.richfield.tmh.scheduler;

import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import za.ac.richfield.tmh.dao.ReminderDao;

@Component
public class PickupReminderJob implements Job {
    private static final Logger log = LoggerFactory.getLogger(PickupReminderJob.class);
    private final ReminderDao reminderDao;

    public PickupReminderJob(ReminderDao reminderDao) {
        this.reminderDao = reminderDao;
    }

    @Override
    public void execute(JobExecutionContext context) {
        int sent = reminderDao.processDueReminders();
        if (sent > 0) {
            log.info("PickupReminderJob dispatched {} T-30 minute pickup reminder(s).", sent);
        }
    }
}
