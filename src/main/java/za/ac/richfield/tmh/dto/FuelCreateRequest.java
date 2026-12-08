package za.ac.richfield.tmh.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record FuelCreateRequest(
        @NotNull Integer tripId,
        @NotNull @DecimalMin(value = "0.01", message = "Litres must be greater than 0") BigDecimal litres,
        @NotNull @DecimalMin(value = "0.00", message = "Cost must be 0 or greater") BigDecimal costZar,
        @NotBlank String stationName
) {}
