package za.ac.richfield.tmh.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record DispatchCreateRequest(
        @NotNull Integer driverId,
        @NotBlank String policyholderName,
        @NotBlank String policyholderPhone,
        @NotBlank String pickupAddress,
        @NotBlank String destinationAddress,
        @NotNull LocalDateTime scheduledStart,
        @NotNull LocalDateTime scheduledEnd,
        String notes
) {}
