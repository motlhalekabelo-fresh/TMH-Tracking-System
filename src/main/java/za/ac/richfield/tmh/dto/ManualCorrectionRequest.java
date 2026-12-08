package za.ac.richfield.tmh.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record ManualCorrectionRequest(
        @NotNull @DecimalMin("0.1") BigDecimal correctedDistanceKm,
        @NotBlank(message = "Correction reason is mandatory for audit compliance") String correctionReason
) {}
