package za.ac.richfield.tmh.dto;

public record LoginResponse(
        String token,
        Integer userId,
        Integer driverId,
        String username,
        String displayName,
        String role
) {}
