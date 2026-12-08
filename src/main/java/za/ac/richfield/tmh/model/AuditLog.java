package za.ac.richfield.tmh.model;

import java.time.LocalDateTime;

public class AuditLog {
    private Integer logId;
    private Integer actingUserId;
    private String actingUsername;
    private String action;
    private String tableAffected;
    private Integer recordId;
    private String details;
    private LocalDateTime createdAt;

    public Integer getLogId() { return logId; }
    public void setLogId(Integer logId) { this.logId = logId; }
    public Integer getActingUserId() { return actingUserId; }
    public void setActingUserId(Integer actingUserId) { this.actingUserId = actingUserId; }
    public String getActingUsername() { return actingUsername; }
    public void setActingUsername(String actingUsername) { this.actingUsername = actingUsername; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getTableAffected() { return tableAffected; }
    public void setTableAffected(String tableAffected) { this.tableAffected = tableAffected; }
    public Integer getRecordId() { return recordId; }
    public void setRecordId(Integer recordId) { this.recordId = recordId; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
