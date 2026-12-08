package za.ac.richfield.tmh.config;

import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import za.ac.richfield.tmh.scheduler.PickupReminderJob;

@Configuration
public class QuartzConfig {

    @Bean
    public JobDetail pickupReminderJobDetail() {
        return JobBuilder.newJob(PickupReminderJob.class)
                .withIdentity("pickupReminderJob")
                .storeDurably()
                .build();
    }

    @Bean
    public Trigger pickupReminderTrigger(JobDetail pickupReminderJobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(pickupReminderJobDetail)
                .withIdentity("pickupReminderTrigger")
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInSeconds(60)
                        .repeatForever())
                .build();
    }
}
