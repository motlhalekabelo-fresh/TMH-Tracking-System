package za.ac.richfield.tmh.dto;

import jakarta.validation.constraints.NotBlank;

public record InvoiceCancelRequest(
        @NotBlank(message = "Cancellation reason is required") String reason
) {}
