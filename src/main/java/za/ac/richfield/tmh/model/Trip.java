package za.ac.richfield.tmh.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Trip {
    private Integer tripId;
    private Integer dispatchId;
    private Integer driverId;
    private String driverName;
    private String policyholderName;
    private String pickupAddress;
    private String destinationAddress;
    private Integer invoiceId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal distanceKm;
    private String trackingMethod;
    private String correctionReason;
    private String status;

    public Integer getTripId() { return tripId; }
    public void setTripId(Integer tripId) { this.tripId = tripId; }
    public Integer getDispatchId() { return dispatchId; }
    public void setDispatchId(Integer dispatchId) { this.dispatchId = dispatchId; }
    public Integer getDriverId() { return driverId; }
    public void setDriverId(Integer driverId) { this.driverId = driverId; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getPolicyholderName() { return policyholderName; }
    public void setPolicyholderName(String policyholderName) { this.policyholderName = policyholderName; }
    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }
    public String getDestinationAddress() { return destinationAddress; }
    public void setDestinationAddress(String destinationAddress) { this.destinationAddress = destinationAddress; }
    public Integer getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Integer invoiceId) { this.invoiceId = invoiceId; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public BigDecimal getDistanceKm() { return distanceKm; }
    public void setDistanceKm(BigDecimal distanceKm) { this.distanceKm = distanceKm; }
    public String getTrackingMethod() { return trackingMethod; }
    public void setTrackingMethod(String trackingMethod) { this.trackingMethod = trackingMethod; }
    public String getCorrectionReason() { return correctionReason; }
    public void setCorrectionReason(String correctionReason) { this.correctionReason = correctionReason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
