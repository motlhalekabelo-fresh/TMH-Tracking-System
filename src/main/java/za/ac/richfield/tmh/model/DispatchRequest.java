package za.ac.richfield.tmh.model;

import java.time.LocalDateTime;

public class DispatchRequest {
    private Integer id;
    private Integer driverId;
    private String driverName;
    private String policyholderName;
    private String policyholderPhone;
    private String pickupAddress;
    private String destinationAddress;
    private LocalDateTime scheduledStart;
    private LocalDateTime scheduledEnd;
    private String status;
    private String notes;
    private Integer activeTripId;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getDriverId() { return driverId; }
    public void setDriverId(Integer driverId) { this.driverId = driverId; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getPolicyholderName() { return policyholderName; }
    public void setPolicyholderName(String policyholderName) { this.policyholderName = policyholderName; }
    public String getPolicyholderPhone() { return policyholderPhone; }
    public void setPolicyholderPhone(String policyholderPhone) { this.policyholderPhone = policyholderPhone; }
    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }
    public String getDestinationAddress() { return destinationAddress; }
    public void setDestinationAddress(String destinationAddress) { this.destinationAddress = destinationAddress; }
    public LocalDateTime getScheduledStart() { return scheduledStart; }
    public void setScheduledStart(LocalDateTime scheduledStart) { this.scheduledStart = scheduledStart; }
    public LocalDateTime getScheduledEnd() { return scheduledEnd; }
    public void setScheduledEnd(LocalDateTime scheduledEnd) { this.scheduledEnd = scheduledEnd; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Integer getActiveTripId() { return activeTripId; }
    public void setActiveTripId(Integer activeTripId) { this.activeTripId = activeTripId; }
}
