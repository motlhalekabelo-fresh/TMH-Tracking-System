package za.ac.richfield.tmh.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FuelRecord {
    private Integer fuelId;
    private Integer tripId;
    private Integer driverId;
    private String driverName;
    private BigDecimal litres;
    private BigDecimal costZar;
    private String stationName;
    private LocalDateTime recordedAt;

    public Integer getFuelId() { return fuelId; }
    public void setFuelId(Integer fuelId) { this.fuelId = fuelId; }
    public Integer getTripId() { return tripId; }
    public void setTripId(Integer tripId) { this.tripId = tripId; }
    public Integer getDriverId() { return driverId; }
    public void setDriverId(Integer driverId) { this.driverId = driverId; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public BigDecimal getLitres() { return litres; }
    public void setLitres(BigDecimal litres) { this.litres = litres; }
    public BigDecimal getCostZar() { return costZar; }
    public void setCostZar(BigDecimal costZar) { this.costZar = costZar; }
    public String getStationName() { return stationName; }
    public void setStationName(String stationName) { this.stationName = stationName; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}
