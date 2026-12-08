package za.ac.richfield.tmh.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record InvoiceGenerateRequest(
        @NotNull Integer driverId,
        @NotNull LocalDate periodStart,
        @NotNull LocalDate periodEnd
) {}
