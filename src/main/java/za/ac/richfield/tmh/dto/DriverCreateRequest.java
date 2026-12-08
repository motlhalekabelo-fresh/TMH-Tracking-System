package za.ac.richfield.tmh.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record DriverCreateRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank String phone,
        @Email @NotBlank String email,
        @NotBlank String username,
        @NotBlank String password
) {}
